package com.helpinghand.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 本地 AI 服务配置（app.ai.*）。
 * <p>
 * 所有地址、端口、超时、模型名均来自 application.yml / 环境变量，业务代码不写死；
 * 上游地址只在后端使用，绝不回传给前端。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.ai")
public class AiServiceProperties {

    private final Lid lid = new Lid();
    private final Asr asr = new Asr();
    private final Ollama ollama = new Ollama();

    @Data
    public static class Lid {
        private String baseUrl = "http://127.0.0.1:8000";
        /** 文本 LID（规则引擎） */
        private String path = "/api/lid";
        /** 音频 LID（wav2vec2 声学模型，multipart） */
        private String audioPath = "/api/lid/audio";
        private boolean enabled = true;
        private Duration connectTimeout = Duration.ofSeconds(1);
        private Duration readTimeout = Duration.ofSeconds(3);
        /** 声学 LID 首次调用需加载 360MB 权重（CPU 冷启动约 10~30 秒），读超时放宽 */
        private Duration audioReadTimeout = Duration.ofSeconds(120);
        private long maxBytes = 10L * 1024 * 1024;
        private int maxChars = 1000;
    }

    @Data
    public static class Asr {
        private String baseUrl = "http://127.0.0.1:8000";
        private String path = "/api/asr";
        private boolean enabled = true;
        private Duration connectTimeout = Duration.ofSeconds(2);
        /** 首次调用需加载 FunASR 权重（实测约 160 秒），读超时不能太短 */
        private Duration readTimeout = Duration.ofSeconds(240);
        private long maxBytes = 10L * 1024 * 1024;
        private int maxSeconds = 30;
    }

    @Data
    public static class Ollama {
        private String baseUrl = "http://127.0.0.1:11434";
        private String path = "/api/chat";
        private String model = "qwen3:4b";
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration readTimeout = Duration.ofSeconds(180);
        private int maxRetries = 1;
        private int historyTurns = 6;
        private int historyChars = 3000;
        /** qwen3:4b 为思考型模型，num_predict 同时包含思考与答复的 token */
        private int maxTokens = 1536;
        private double temperature = 0.3;
        private boolean think = true;
        private int maxTextChars = 500;
        private int historyLimit = 50;
    }
}