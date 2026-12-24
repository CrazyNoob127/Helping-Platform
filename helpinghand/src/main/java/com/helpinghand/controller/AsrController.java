package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.AsrResultVO;
import com.helpinghand.service.AsrService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "语音识别", description = "调用本地 FunASR 将录音转写为文字")
@RestController
@RequestMapping("/api/asr")
@RequiredArgsConstructor
public class AsrController {

    private final AsrService asrService;

    @Operation(summary = "语音转文字（multipart: file）")
    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<AsrResultVO> transcribe(@RequestPart(value = "file", required = false) MultipartFile file) {
        return Result.success(asrService.transcribe(file));
    }
}