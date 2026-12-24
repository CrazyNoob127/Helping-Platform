package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.LidRequest;
import com.helpinghand.dto.LidResultVO;
import com.helpinghand.service.LidService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "语种识别", description = "调用本地 LID 识别文本/音频语种（文本走规则引擎，音频走 wav2vec2 声学模型）")
@RestController
@RequestMapping("/api/lid")
@RequiredArgsConstructor
public class LidController {

    private final LidService lidService;

    @Operation(summary = "识别文本语种")
    @PostMapping("/recognize")
    public Result<LidResultVO> recognize(@RequestBody(required = false) LidRequest request) {
        return Result.success(lidService.recognize(request == null ? null : request.getText()));
    }

    @Operation(summary = "识别音频语种（multipart: file，声学模型 w2v_base_lid15_v2）")
    @PostMapping(value = "/recognize-audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<LidResultVO> recognizeAudio(@RequestPart(value = "file", required = false) MultipartFile file) {
        return Result.success(lidService.recognizeAudio(file));
    }
}