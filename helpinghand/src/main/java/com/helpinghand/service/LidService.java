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
import org.springframework.web.multipart.MultipartFile;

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
import java.util.UUID;

/**
 * 本地 LID 语种识别代理：
 * <ul>
 *   <li>文本：POST {app.ai.lid.base-url}/api/lid（规则引擎）</li>
 *   <li>音频：POST {app.ai.lid.base-url}/api/lid/audio（wav2vec2 声学模型，multipart，内存转发不落地）</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LidService {

    private final AiServiceProperties props;
    private final ObjectMapper objectMapper;

    private volatile HttpClient client;

    // ------------------------------------------------------------------
    // 文本 LID
    // ------------------------------------------------------------------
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
        return parseResult(response.body(), text);
    }

    // ------------------------------------------------------------------
    // 音频 LID（声学模型，w2v_base_lid15_v2）
    // ------------------------------------------------------------------
    public LidResultVO recognizeAudio(MultipartFile file) {
        AiServiceProperties.Lid cfg = props.getLid();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "ai.lid.emptyFile");
        }
        if (file.getSize() > cfg.getMaxBytes()) {
            throw new BusinessException(413, "ai.lid.tooLarge");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(400, "ai.lid.emptyFile");
        }
        String format = AsrService.detectFormat(bytes);
        if (format == null) {
            throw new BusinessException(415, "ai.lid.badType");
        }
        if (!cfg.isEnabled()) {
            throw new BusinessException(503, "ai.lid.unavailable");
        }
        String boundary = "----HH" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = AsrService.buildMultipart(boundary, bytes, "audio." + format, AsrService.mimeOf(format), null);
        Duration readTimeout = cfg.getAudioReadTimeout() == null ? Duration.ofSeconds(120) : cfg.getAudioReadTimeout();
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint(cfg.getBaseUrl(), cfg.getAudioPath())))
                    .timeout(readTimeout)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            response = client(cfg).send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            log.warn("音频 LID 服务超时（首次加载声学权重较慢）");
            throw new BusinessException(504, "ai.lid.timeout");
        } catch (IOException e) {
            log.warn("音频 LID 服务不可用: {}", e.toString());
            throw new BusinessException(503, "ai.lid.unavailable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(503, "ai.lid.unavailable");
        }
        int status = response.statusCode();
        if (status / 100 != 2) {
            JsonNode node = parse(response.body());
            String code = node == null ? "" : node.path("code").asText("");
            log.warn("音频 LID 服务返回异常状态: {} code={}", status, code);
            throw mapAudioError(status, code);
        }
        return parseResult(response.body(), "");
    }

    private BusinessException mapAudioError(int status, String code) {
        return switch (code) {
            case "LID_EMPTY_FILE" -> new BusinessException(400, "ai.lid.emptyFile");
            case "LID_TOO_LARGE" -> new BusinessException(413, "ai.lid.tooLarge");
            case "LID_BAD_FORMAT" -> new BusinessException(415, "ai.lid.badType");
            case "LID_TOO_LONG" -> new BusinessException(422, "ai.lid.audioTooLong");
            case "LID_AUDIO_TOO_SHORT" -> new BusinessException(422, "ai.lid.audioTooShort");
            case "LID_AUDIO_UNUSABLE" -> new BusinessException(422, "ai.lid.unusable");
            case "LID_MODEL_MISSING" -> new BusinessException(503, "ai.lid.modelMissing");
            case "LID_INFERENCE_FAILED", "LID_UNAVAILABLE" -> new BusinessException(503, "ai.lid.unavailable");
            default -> switch (status) {
                case 400 -> new BusinessException(400, "ai.lid.emptyFile");
                case 413 -> new BusinessException(413, "ai.lid.tooLarge");
                case 415 -> new BusinessException(415, "ai.lid.badType");
                case 422 -> new BusinessException(422, "ai.lid.unusable");
                case 503 -> new BusinessException(503, "ai.lid.unavailable");
                default -> new BusinessException(502, "ai.lid.badResponse");
            };
        };
    }

    private JsonNode parse(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (IOException e) {
            return null;
        }
    }

    private LidResultVO parseResult(String body, String text) {
        JsonNode node = parse(body);
        if (node == null) {
            throw new BusinessException(502, "ai.lid.badResponse");
        }
        try {
            String code = node.path("languageCode").asText("");
            String name = node.path("languageName").asText("");
            double confidence = node.path("confidence").asDouble(0);
            JsonNode rawNode = node.path("raw");
            Map<String, Object> raw = new LinkedHashMap<>();
            if (rawNode.isObject()) {
                for (String key : new String[]{"method", "engine", "model"}) {
                    if (rawNode.has(key)) {
                        raw.put(key, rawNode.path(key).asText(""));
                    }
                }
                if (rawNode.has("low_confidence")) {
                    raw.put("lowConfidence", rawNode.path("low_confidence").asBoolean(false));
                }
                if (rawNode.has("lowConfidence")) {
                    raw.put("lowConfidence", rawNode.path("lowConfidence").asBoolean(false));
                }
                if (rawNode.has("chars")) {
                    raw.put("chars", rawNode.path("chars").asInt(0));
                }
                for (String key : new String[]{"numWindows", "windowAgreement", "margin", "durationSec"}) {
                    if (rawNode.has(key)) {
                        raw.put(key, rawNode.path(key).asDouble(0));
                    }
                }
                if (rawNode.path("topk").isArray()) {
                    raw.put("topk", rawNode.path("topk"));
                }
            }
            boolean flaggedLow = Boolean.TRUE.equals(raw.get("lowConfidence"));
            boolean low = code.isEmpty() || flaggedLow || confidence < 0.55;
            return new LidResultVO(text, code, null, name, confidence, low, raw);
        } catch (RuntimeException e) {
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