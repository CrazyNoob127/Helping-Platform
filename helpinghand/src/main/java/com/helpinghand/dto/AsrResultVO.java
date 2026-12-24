package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "FunASR 语音识别结果")
public class AsrResultVO {

    @Schema(description = "识别出的文字")
    private String text;

    @Schema(description = "语种代码；未识别为空串")
    private String languageCode;

    @Schema(description = "语种展示名；未识别为空串")
    private String languageName;

    @Schema(description = "对识别文本做语种识别的置信度")
    private Double confidence;

    @Schema(description = "是否未识别/低置信")
    private Boolean lowConfidence;

    @Schema(description = "音频时长（毫秒）")
    private Long durationMs;
}