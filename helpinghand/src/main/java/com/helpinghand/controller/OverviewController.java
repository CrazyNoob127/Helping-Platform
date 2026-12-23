package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.OverviewVO;
import com.helpinghand.service.OverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "公开概览", description = "登录页与首页使用的实时统计、最新动态与公告")
@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class OverviewController {

    private final OverviewService overviewService;

    @Operation(summary = "平台概览：统计数字 + 最新动态 + 平台公告")
    @GetMapping
    public Result<OverviewVO> overview() {
        return Result.success(overviewService.overview());
    }
}
