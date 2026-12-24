package com.helpinghand.controller;

import com.helpinghand.common.Result;
import com.helpinghand.dto.AccessiblePublishRequest;
import com.helpinghand.dto.AccessiblePublishResponse;
import com.helpinghand.dto.AccessibleStatusResponse;
import com.helpinghand.service.AccessibleTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视障人士免登录发布悬赏接口。
 * 路径前缀 /api/accessible 已在 WebMvcConfig 中排除登录拦截器；
 * 查询接口凭发布时返回的匿名凭证访问，不接受用户账号令牌。
 */
@Tag(name = "无障碍免登录发布", description = "视障人士免登录发布悬赏、匿名凭证查询状态")
@RestController
@RequestMapping("/api/accessible")
@RequiredArgsConstructor
public class AccessibleTaskController {

    private final AccessibleTaskService accessibleTaskService;

    @Operation(summary = "免登录发布悬赏")
    @PostMapping("/tasks")
    public Result<AccessiblePublishResponse> publish(@RequestBody(required = false) AccessiblePublishRequest request,
                                                     HttpServletRequest http) {
        return Result.success("accessible.published", accessibleTaskService.publish(request, clientIp(http)));
    }

    @Operation(summary = "凭匿名凭证查询悬赏状态（被接取 / 状态流转）")
    @GetMapping("/tasks/{id}")
    public Result<AccessibleStatusResponse> status(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-Anonymous-Credential", required = false) String headerCredential,
            @RequestParam(value = "credential", required = false) String paramCredential,
            HttpServletRequest http) {
        String credential = headerCredential != null && !headerCredential.isBlank()
                ? headerCredential : paramCredential;
        return Result.success("common.success", accessibleTaskService.status(id, credential, clientIp(http)));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            String first = comma > 0 ? forwarded.substring(0, comma) : forwarded;
            if (!first.isBlank()) {
                return first.trim();
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }
}