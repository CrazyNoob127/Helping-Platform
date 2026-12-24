package com.helpinghand.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.SupportPrompt;
import com.helpinghand.config.AiServiceProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 本地 Ollama /api/chat 流式客户端（NDJSON）。
 * <p>
 * qwen3:4b 为思考型模型：请求带 "think": true，Ollama 会把思考内容放在 message.thinking，
 * 这里只取 message.content 作为答复逐段回调；思考 token 也计入 num_predict。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OllamaChatService {

    private final AiServiceProperties props;
    private final ObjectMapper objectMapper;

    private volatile HttpClient client;

    /** 流式结果：complete=false 表示客户端主动停止或上游中断，content 为已生成部分。 */
    public record StreamResult(String content, boolean complete, String doneReason) {
    }

    /** 客户端已断开（停止生成），不再继续写 SSE，也不再抛给全局异常。 */
    public static class ClientAbortedException extends RuntimeException {
        public ClientAbortedException(Throwable cause) {
            super(cause);
        }
    }

    /**
     * 调用 Ollama 并逐段回调增量文字。
     *
     * @param turns   system + 历史 + 本轮，最后一条必须是 user
     * @param onDelta 增量回调（在请求线程同步执行）
     */
    public StreamResult stream(List<SupportPrompt.Turn> turns, Consumer<String> onDelta) {
        AiServiceProperties.Ollama cfg = props.getOllama();
        String payload = buildPayload(cfg, turns);
        int attempts = Math.max(1, cfg.getMaxRetries() + 1);
        IOException lastError = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return doStream(cfg, payload, onDelta);
            } catch (HttpTimeoutException e) {
                // 超时不重试：本地推理超时重试只会让用户等更久
                throw new BusinessException(504, "support.timeout");
            } catch (ConnectFailed e) {
                lastError = e;
                log.warn("Ollama 连接失败(第 {} 次): {}", attempt, e.getCause() == null ? "" : e.getCause().toString());
            } catch (IOException e) {
                lastError = e;
                log.warn("Ollama 读流中断(第 {} 次): {}", attempt, e.toString());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BusinessException(503, "support.unavailable");
            }
        }
        if (lastError != null) {
            throw new BusinessException(503, "support.unavailable");
        }
        throw new BusinessException(503, "support.unavailable");
    }

    private String buildPayload(AiServiceProperties.Ollama cfg, List<SupportPrompt.Turn> turns) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", cfg.getModel());
        body.put("stream", true);
        body.put("think", cfg.isThink());
        List<Map<String, String>> messages = new ArrayList<>();
        for (SupportPrompt.Turn turn : turns) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("role", turn.role());
            m.put("content", turn.content());
            messages.add(m);
        }
        body.put("messages", messages);
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", cfg.getTemperature());
        options.put("num_predict", cfg.getMaxTokens());
        body.put("options", options);
        try {
            return objectMapper.writeValueAsString(body);
        } catch (IOException e) {
            throw new BusinessException(500, "error.server");
        }
    }

    private StreamResult doStream(AiServiceProperties.Ollama cfg, String payload, Consumer<String> onDelta)
            throws IOException, InterruptedException {
        AiServiceProperties.Ollama o = props.getOllama();
        HttpRequest request = HttpRequest.newBuilder(URI.create(LidService.endpoint(o.getBaseUrl(), o.getPath())))
                .timeout(o.getReadTimeout() == null ? Duration.ofSeconds(180) : o.getReadTimeout())
                .header("Content-Type", "application/json")
                .header("Accept", "application/x-ndjson")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
        HttpResponse<InputStream> response;
        try {
            response = client(o).send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpTimeoutException e) {
            throw e;
        } catch (IOException e) {
            throw new ConnectFailed(e);
        }
        try (InputStream in = response.body();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            if (response.statusCode() / 100 != 2) {
                String err = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                log.warn("Ollama 返回异常状态 {}: {}", response.statusCode(), err);
                if (err.contains("not found")) {
                    throw new BusinessException(503, "support.modelMissing");
                }
                throw new BusinessException(502, "support.badResponse");
            }
            StringBuilder full = new StringBuilder();
            String doneReason = "";
            boolean sawDone = false;
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                JsonNode node;
                try {
                    node = objectMapper.readTree(line);
                } catch (IOException e) {
                    log.warn("Ollama 返回了无法解析的行，已跳过");
                    continue;
                }
                if (node.hasNonNull("error")) {
                    String errMsg = node.path("error").asText("");
                    log.warn("Ollama 流内错误: {}", errMsg);
                    if (errMsg.contains("not found")) {
                        throw new BusinessException(503, "support.modelMissing");
                    }
                    throw new BusinessException(502, "support.badResponse");
                }
                JsonNode message = node.path("message");
                // 只取 content，忽略 thinking
                String piece = message.path("content").asText("");
                if (!piece.isEmpty()) {
                    full.append(piece);
                    try {
                        onDelta.accept(piece);
                    } catch (UncheckedIOException abort) {
                        throw new ClientAbortedException(abort.getCause());
                    }
                }
                if (node.path("done").asBoolean(false)) {
                    sawDone = true;
                    doneReason = node.path("done_reason").asText("");
                    break;
                }
            }
            if (full.isEmpty()) {
                if (sawDone && "length".equals(doneReason)) {
                    log.warn("Ollama 在思考阶段耗尽 max_tokens，可调大 app.ai.ollama.max-tokens");
                    return new StreamResult("", false, doneReason);
                }
                return new StreamResult("", false, doneReason);
            }
            return new StreamResult(full.toString(), sawDone, doneReason);
        }
    }

    private HttpClient client(AiServiceProperties.Ollama cfg) {
        HttpClient local = client;
        if (local == null) {
            synchronized (this) {
                local = client;
                if (local == null) {
                    local = HttpClient.newBuilder()
                            .connectTimeout(cfg.getConnectTimeout() == null ? Duration.ofSeconds(2) : cfg.getConnectTimeout())
                            .version(HttpClient.Version.HTTP_1_1)
                            .build();
                    client = local;
                }
            }
        }
        return local;
    }

    private static class ConnectFailed extends IOException {
        ConnectFailed(IOException cause) {
            super(cause);
        }
    }
}