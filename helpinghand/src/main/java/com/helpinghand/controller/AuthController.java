package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.LoginRequest;
import com.helpinghand.dto.LoginResponse;
import com.helpinghand.entity.SysUser;
import com.helpinghand.service.AuthService;
import com.helpinghand.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证", description = "登录、退出、当前用户")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success("auth.loginSuccess", authService.login(request));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        Object token = request.getAttribute("token");
        if (token != null) {
            authService.logout(token.toString());
        }
        return Result.success();
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<SysUser> me() {
        return Result.success(userService.getById(CurrentUser.get()));
    }

    @Operation(summary = "注册（前端暂无注册页，保留接口）")
    @PostMapping("/register")
    public Result<SysUser> register(@RequestBody SysUser user) {
        return Result.success("auth.registerSuccess", userService.register(user));
    }
}
