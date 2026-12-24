package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "LID 语种识别请求")
public class LidRequest {

    @Schema(description = "需要识别语种的文字", example = "明天能来修水管吗")
    private String text;
}