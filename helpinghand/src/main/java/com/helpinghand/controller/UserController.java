package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.entity.SysUser;
import com.helpinghand.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "用户", description = "用户列表、详情、修改、技能标签")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "用户列表")
    @GetMapping("/list")
    public Result<List<SysUser>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String role,
                                      @RequestParam(required = false) String status) {
        return Result.success(userService.list(keyword, role, status));
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<SysUser> me() {
        return Result.success(userService.getById(CurrentUser.get()));
    }

    @Operation(summary = "全部技能标签")
    @GetMapping("/skills/all")
    public Result<List<String>> allSkills() {
        return Result.success(userService.allSkillNames());
    }

    @Operation(summary = "用户详情")
    @GetMapping("/{id}")
    public Result<SysUser> detail(@PathVariable String id) {
        return Result.success(userService.getById(id));
    }

    @Operation(summary = "用户技能标签")
    @GetMapping("/{id}/skills")
    public Result<List<String>> skills(@PathVariable String id) {
        return Result.success(userService.skillsOf(id));
    }

    @Operation(summary = "修改用户信息")
    @PutMapping("/{id}")
    public Result<SysUser> update(@PathVariable String id, @RequestBody SysUser payload) {
        return Result.success("user.updated", userService.update(id, payload));
    }

    @Operation(summary = "注册用户")
    @PostMapping
    public Result<SysUser> register(@RequestBody SysUser payload) {
        return Result.success("auth.registerSuccess", userService.register(payload));
    }
}
