package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.EvaluationRequest;
import com.helpinghand.entity.UserEvaluation;
import com.helpinghand.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "评价", description = "提交评价、评价列表、用户评价")
@RestController
@RequestMapping("/api/evaluation")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @Operation(summary = "提交评价")
    @PostMapping
    public Result<UserEvaluation> submit(@RequestBody EvaluationRequest request) {
        return Result.success("evaluation.success", evaluationService.submit(request));
    }

    @Operation(summary = "评价列表（可按被评价人 / 评价人筛选）")
    @GetMapping("/list")
    public Result<List<UserEvaluation>> list(@RequestParam(required = false) String revieweeId,
                                             @RequestParam(required = false) String reviewerId) {
        return Result.success(evaluationService.list(revieweeId, reviewerId));
    }

    @Operation(summary = "查询用户收到的评价")
    @GetMapping("/user/{userId}")
    public Result<List<UserEvaluation>> ofUser(@PathVariable String userId) {
        return Result.success(evaluationService.list(userId, null));
    }

    @Operation(summary = "全部评价（管理端）")
    @GetMapping("/all")
    public Result<List<UserEvaluation>> all() {
        return Result.success(evaluationService.all());
    }
}
