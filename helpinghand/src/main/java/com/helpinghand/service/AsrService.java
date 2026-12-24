package com.helpinghand.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.config.AiServiceProperties;
import com.helpinghand.dto.AsrResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

/**
 * 本地 FunASR 语音识别代理：POST {app.ai.asr.base-url}/api/asr（multipart）。
 * <p>
 * 只做内存转发，不落地保存音频；类型按魔数校验，大小在上传前后双重校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AsrService {

    private static final byte[] WAV = {'R', 'I', 'F', 'F'};
    private static final byte[] FLAC = {'f', 'L', 'a', 'C'};
    private static final byte[] OGG = {'O', 'g', 'g', 'S'};

    private final AiServiceProperties props;
    private final ObjectMapper objectMapper;

    private volatile HttpClient client;

    public AsrResultVO transcribe(MultipartFile file) {
        AiServiceProperties.Asr cfg = props.getAsr();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "ai.asr.emptyFile");
        }
        if (file.getSize() > cfg.getMaxBytes()) {
            throw new BusinessException(413, "ai.asr.tooLarge");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(400, "ai.asr.emptyFile");
        }
        String format = detectFormat(bytes);
        if (format == null) {
            throw new BusinessException(415, "ai.asr.badType");
        }
        if (!cfg.isEnabled()) {
            throw new BusinessException(503, "ai.asr.unavailable");
        }
        String boundary = "----HH" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = buildMultipart(boundary, bytes, "audio." + format, mimeOf(format), "auto");
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(LidService.endpoint(cfg.getBaseUrl(), cfg.getPath())))
                    .timeout(cfg.getReadTimeout() == null ? Duration.ofSeconds(240) : cfg.getReadTimeout())
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
            response = client(cfg).send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            log.warn("ASR 服务超时（首次加载模型约需 160 秒）");
            throw new BusinessException(504, "ai.asr.timeout");
        } catch (IOException e) {
            log.warn("ASR 服务不可用: {}", e.toString());
            throw new BusinessException(503, "ai.asr.unavailable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(503, "ai.asr.unavailable");
        }
        int status = response.statusCode();
        JsonNode node = parse(response.body());
        if (status / 100 != 2) {
            log.warn("ASR 服务返回异常状态: {} code={}", status, node == null ? "" : node.path("code").asText(""));
            throw mapError(status, node);
        }
        if (node == null) {
            throw new BusinessException(502, "ai.asr.badResponse");
        }
        String text = node.path("text").asText("").trim();
        if (text.isEmpty()) {
            throw new BusinessException(422, "ai.asr.unusable");
        }
        JsonNode language = node.path("language");
        String code = language.isObject() ? language.path("languageCode").asText("") : "";
        String name = language.isObject() ? language.path("languageName").asText("") : "";
        double confidence = language.isObject() && language.has("confidence") ? language.path("confidence").asDouble(0) : 0;
        long durationMs = Math.round(node.path("duration").asDouble(0) * 1000);
        return new AsrResultVO(text, code, name, confidence, code.isEmpty(), durationMs);
    }

    private BusinessException mapError(int status, JsonNode node) {
        String code = node == null ? "" : node.path("code").asText("");
        return switch (code) {
            case "ASR_EMPTY_FILE" -> new BusinessException(400, "ai.asr.emptyFile");
            case "ASR_TOO_LARGE" -> new BusinessException(413, "ai.asr.tooLarge");
            case "ASR_BAD_FORMAT" -> new BusinessException(415, "ai.asr.badType");
            case "ASR_TOO_LONG" -> new BusinessException(422, "ai.asr.tooLong");
            case "ASR_UNUSABLE" -> new BusinessException(422, "ai.asr.unusable");
            case "ASR_MODEL_MISSING", "ASR_INFERENCE_FAILED" -> new BusinessException(503, "ai.asr.unavailable");
            default -> switch (status) {
                case 400 -> new BusinessException(400, "ai.asr.emptyFile");
                case 413 -> new BusinessException(413, "ai.asr.tooLarge");
                case 415 -> new BusinessException(415, "ai.asr.badType");
                case 422 -> new BusinessException(422, "ai.asr.unusable");
                case 503 -> new BusinessException(503, "ai.asr.unavailable");
                default -> new BusinessException(502, "ai.asr.badResponse");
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

    /** 按文件头识别 WAV / MP3 / FLAC / OGG；未知返回 null。 */
    static String detectFormat(byte[] b) {
        if (b == null || b.length < 4) {
            return null;
        }
        if (startsWith(b, WAV)) {
            return "wav";
        }
        if (startsWith(b, FLAC)) {
            return "flac";
        }
        if (startsWith(b, OGG)) {
            return "ogg";
        }
        if (startsWith(b, new byte[]{'I', 'D', '3'})) {
            return "mp3";
        }
        // MPEG 帧同步：11 个连续 1 位
        int b0 = b[0] & 0xFF;
        int b1 = b[1] & 0xFF;
        if (b0 == 0xFF && (b1 & 0xE0) == 0xE0) {
            return "mp3";
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] head) {
        for (int i = 0; i < head.length; i++) {
            if (data[i] != head[i]) {
                return false;
            }
        }
        return true;
    }

    static String mimeOf(String format) {
        return switch (format.toLowerCase(Locale.ROOT)) {
            case "wav" -> "audio/wav";
            case "mp3" -> "audio/mpeg";
            case "flac" -> "audio/flac";
            default -> "audio/ogg";
        };
    }

    /**
     * 组装 multipart 请求体（内存转发，不落地）。
     * language 非空时追加 language 表单字段；LID 音频接口不需要该字段时传 null。
     */
    static byte[] buildMultipart(String boundary, byte[] audio, String filename, String mime, String language) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(audio.length + 512);
        String head = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + mime + "\r\n\r\n";
        try {
            out.write(head.getBytes(StandardCharsets.UTF_8));
            out.write(audio);
            if (language != null) {
                String languagePart = "\r\n--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"language\"\r\n\r\n"
                        + language + "\r\n";
                out.write(languagePart.getBytes(StandardCharsets.UTF_8));
            } else {
                out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    private HttpClient client(AiServiceProperties.Asr cfg) {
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
}