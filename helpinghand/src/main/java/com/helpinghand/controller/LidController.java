package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.LidRequest;
import com.helpinghand.dto.LidResultVO;
import com.helpinghand.service.LidService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "语种识别", description = "调用本地 LID 识别文本语种")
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
}