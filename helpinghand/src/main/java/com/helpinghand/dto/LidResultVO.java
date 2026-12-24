package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "LID 语种识别结果")
public class LidResultVO {

    @Schema(description = "规范化后的原文")
    private String text;

    @Schema(description = "语种代码（zh/en/yue/ja/ko/...），未识别为空串")
    private String languageCode;

    @Schema(description = "三字母语种代码（可选）")
    private String languageCode3;

    @Schema(description = "语种展示名（中文 / English / 日本語 ...），未识别为空串")
    private String languageName;

    @Schema(description = "置信度 0~1")
    private Double confidence;

    @Schema(description = "是否低置信/未识别")
    private Boolean lowConfidence;

    @Schema(description = "诊断信息（判定方法、候选分数等，不含任何内部地址）")
    private Map<String, Object> raw;
}