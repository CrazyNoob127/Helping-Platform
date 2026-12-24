package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.MatchRequest;
import com.helpinghand.dto.MatchResult;
import com.helpinghand.entity.MatchRecord;
import com.helpinghand.service.MatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "智能匹配", description = "按距离、技能、评价、完成率、空闲状态计算推荐")
@RestController
@RequestMapping("/api/match")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @Operation(summary = "执行智能匹配")
    @PostMapping("/run")
    public Result<MatchResult> run(@RequestBody MatchRequest request) {
        return Result.success("match.done", matchService.run(request));
    }

    @Operation(summary = "匹配记录列表")
    @GetMapping("/records")
    public Result<List<MatchRecord>> records() {
        return Result.success(matchService.records());
    }
}
