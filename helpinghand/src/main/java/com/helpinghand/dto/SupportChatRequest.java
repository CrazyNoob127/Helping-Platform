package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "平台客服对话请求")
public class SupportChatRequest {

    @Schema(description = "用户输入的文字（不含语种后缀）", example = "How do I reset my password?")
    private String text;

    @Schema(description = "LID 语种代码（可空；为空时后端再调用一次 LID）")
    private String languageCode;

    @Schema(description = "LID 语种展示名（可空）")
    private String languageName;
}