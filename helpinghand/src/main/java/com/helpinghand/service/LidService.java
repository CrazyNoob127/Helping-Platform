package com.helpinghand.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.TextWithLanguage;
import com.helpinghand.config.AiServiceProperties;
import com.helpinghand.dto.LidResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 本地 LID 语种识别代理：POST {app.ai.lid.base-url}/api/lid。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LidService {

    private final AiServiceProperties props;
    private final ObjectMapper objectMapper;

    private volatile HttpClient client;

    public LidResultVO recognize(String rawText) {
        AiServiceProperties.Lid cfg = props.getLid();
        String text = TextWithLanguage.normalize(rawText, cfg.getMaxChars());
        if (text == null) {
            throw new BusinessException(400, "ai.lid.tooLong");
        }
        if (text.isEmpty()) {
            throw new BusinessException(400, "ai.lid.emptyText");
        }
        if (!cfg.isEnabled()) {
            throw new BusinessException(503, "ai.lid.unavailable");
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(Map.of("text", text));
        } catch (IOException e) {
            throw new BusinessException(400, "ai.lid.emptyText");
        }
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint(cfg.getBaseUrl(), cfg.getPath())))
                    .timeout(cfg.getReadTimeout())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            response = client(cfg).send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new BusinessException(504, "ai.lid.timeout");
        } catch (IOException e) {
            log.warn("LID 服务不可用: {}", e.toString());
            throw new BusinessException(503, "ai.lid.unavailable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(503, "ai.lid.unavailable");
        }
        int status = response.statusCode();
        if (status / 100 != 2) {
            log.warn("LID 服务返回异常状态: {}", status);
            if (status == 400) {
                throw new BusinessException(400, "ai.lid.tooLong");
            }
            if (status == 503) {
                throw new BusinessException(503, "ai.lid.unavailable");
            }
            throw new BusinessException(502, "ai.lid.badResponse");
        }
        try {
            JsonNode node = objectMapper.readTree(response.body());
            String code = node.path("languageCode").asText("");
            String name = node.path("languageName").asText("");
            double confidence = node.path("confidence").asDouble(0);
            JsonNode rawNode = node.path("raw");
            Map<String, Object> raw = new LinkedHashMap<>();
            if (rawNode.isObject()) {
                if (rawNode.has("method")) {
                    raw.put("method", rawNode.path("method").asText(""));
                }
                if (rawNode.has("low_confidence")) {
                    raw.put("lowConfidence", rawNode.path("low_confidence").asBoolean(false));
                }
                if (rawNode.has("chars")) {
                    raw.put("chars", rawNode.path("chars").asInt(0));
                }
                if (rawNode.path("topk").isArray()) {
                    raw.put("topk", rawNode.path("topk"));
                }
            }
            boolean low = code.isEmpty() || confidence < 0.55;
            return new LidResultVO(text, code, null, name, confidence, low, raw);
        } catch (IOException e) {
            log.warn("LID 响应解析失败: {}", e.toString());
            throw new BusinessException(502, "ai.lid.badResponse");
        }
    }

    private HttpClient client(AiServiceProperties.Lid cfg) {
        HttpClient local = client;
        if (local == null) {
            synchronized (this) {
                local = client;
                if (local == null) {
                    local = HttpClient.newBuilder()
                            .connectTimeout(cfg.getConnectTimeout() == null ? Duration.ofSeconds(1) : cfg.getConnectTimeout())
                            .version(HttpClient.Version.HTTP_1_1)
                            .build();
                    client = local;
                }
            }
        }
        return local;
    }

    static String endpoint(String baseUrl, String path) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String suffix = path == null ? "" : path.trim();
        if (!suffix.startsWith("/")) {
            suffix = "/" + suffix;
        }
        return base + suffix;
    }
}