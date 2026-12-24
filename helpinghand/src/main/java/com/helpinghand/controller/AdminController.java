package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.DashboardVO;
import com.helpinghand.dto.TaskQuery;
import com.helpinghand.entity.MatchRecord;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysCategory;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.entity.UserEvaluation;
import com.helpinghand.service.AdminService;
import com.helpinghand.service.ConfigService;
import com.helpinghand.service.EvaluationService;
import com.helpinghand.service.MatchService;
import com.helpinghand.service.OrderService;
import com.helpinghand.service.TaskService;
import com.helpinghand.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "管理后台", description = "统计数据与用户、任务、订单、匹配、评价管理")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final UserService userService;
    private final TaskService taskService;
    private final OrderService orderService;
    private final MatchService matchService;
    private final EvaluationService evaluationService;
    private final ConfigService configService;

    @Operation(summary = "数据驾驶舱")
    @GetMapping("/dashboard")
    public Result<DashboardVO> dashboard() {
        return Result.success(adminService.dashboard());
    }

    @Operation(summary = "用户列表")
    @GetMapping("/users")
    public Result<List<SysUser>> users(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String role,
                                       @RequestParam(required = false) String status) {
        return Result.success(userService.list(keyword, role, status));
    }

    @Operation(summary = "修改用户状态")
    @PatchMapping("/users/{id}/status")
    public Result<SysUser> updateUserStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        return Result.success("admin.statusUpdated", adminService.updateUserStatus(id, body.get("status")));
    }

    @Operation(summary = "任务列表")
    @GetMapping("/tasks")
    public Result<List<RewardTask>> tasks(TaskQuery query) {
        query.setPage(1);
        query.setPageSize(500);
        return Result.success(taskService.page(query).getList());
    }

    @Operation(summary = "修改任务状态")
    @PatchMapping("/tasks/{id}/status")
    public Result<RewardTask> updateTaskStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        return Result.success("admin.statusUpdated", adminService.updateTaskStatus(id, body.get("status")));
    }

    @Operation(summary = "订单列表")
    @GetMapping("/orders")
    public Result<List<TaskOrder>> orders(@RequestParam(required = false) String status) {
        return Result.success(orderService.list(status));
    }

    @Operation(summary = "匹配记录")
    @GetMapping("/matches")
    public Result<List<MatchRecord>> matches() {
        return Result.success(matchService.records());
    }

    @Operation(summary = "评价列表")
    @GetMapping("/evaluations")
    public Result<List<UserEvaluation>> evaluations() {
        return Result.success(evaluationService.all());
    }

    @Operation(summary = "核验评价")
    @PatchMapping("/evaluations/{id}/verify")
    public Result<UserEvaluation> verifyEvaluation(@PathVariable String id) {
        return Result.success("evaluation.verified", evaluationService.verify(id));
    }

    @Operation(summary = "分类统计")
    @GetMapping("/categories")
    public Result<List<SysCategory>> categories() {
        return Result.success(taskService.categories());
    }

    @Operation(summary = "读取平台配置（系统设置）")
    @GetMapping("/config")
    public Result<Map<String, String>> config() {
        return Result.success(configService.all());
    }

    @Operation(summary = "保存平台配置（权重合计必须为 100%）")
    @PutMapping("/config")
    public Result<Map<String, String>> saveConfig(@RequestBody Map<String, String> body) {
        return Result.success("config.saved", configService.save(body));
    }

    @Operation(summary = "修改当前管理员密码")
    @PostMapping("/password")
    public Result<Map<String, Object>> changePassword(@RequestBody Map<String, String> body) {
        return Result.success("admin.passwordUpdated",
                adminService.changePassword(CurrentUser.get(), body.get("oldPassword"), body.get("newPassword")));
    }

    @Operation(summary = "给指定用户发送系统提醒")
    @PostMapping("/users/{id}/notify")
    public Result<Map<String, Object>> notifyUser(@PathVariable String id,
                                                  @RequestBody(required = false) Map<String, String> body) {
        String content = body == null ? null : body.get("content");
        return Result.success("admin.notifySent", adminService.notifyUser(id, content));
    }
}
