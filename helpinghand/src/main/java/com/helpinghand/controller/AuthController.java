package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.LoginRequest;
import com.helpinghand.dto.LoginResponse;
import com.helpinghand.dto.RegisterRequest;
import com.helpinghand.dto.SessionStatus;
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

    @Operation(summary = "校验当前 token 是否有效（供前端路由守卫使用）")
    @GetMapping("/session")
    public Result<SessionStatus> session(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        String token = "";
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7);
        }
        return Result.success("common.success", authService.session(token));
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<SysUser> me() {
        return Result.success(userService.getById(CurrentUser.get()));
    }

    @Operation(summary = "注册新用户")
    @PostMapping("/register")
    public Result<SysUser> register(@RequestBody RegisterRequest request) {
        SysUser payload = new SysUser();
        payload.setAccount(request.getAccount());
        payload.setPassword(request.getPassword());
        payload.setName(request.getName());
        payload.setPhone(request.getPhone());
        payload.setCommunity(request.getCommunity());
        return Result.success("auth.registerSuccess", userService.register(payload));
    }
}
