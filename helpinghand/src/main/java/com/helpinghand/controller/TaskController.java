package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.PageResult;
import com.helpinghand.common.Result;
import com.helpinghand.dto.TaskQuery;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysCategory;
import com.helpinghand.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "悬赏任务", description = "列表、详情、发布、修改、删除、我的任务")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @Operation(summary = "悬赏任务列表（支持分类、关键词、社区、紧急度筛选）")
    @GetMapping({"/tasks", "/task/list"})
    public Result<PageResult<RewardTask>> list(TaskQuery query) {
        return Result.success(taskService.page(query));
    }

    @Operation(summary = "我的任务：type=published / accepted")
    @GetMapping({"/tasks/my", "/task/my"})
    public Result<List<RewardTask>> myTasks(@RequestParam(defaultValue = "published") String type) {
        return Result.success(taskService.myTasks(CurrentUser.get(), type));
    }

    @Operation(summary = "任务分类（含任务数量）")
    @GetMapping({"/tasks/categories", "/task/categories"})
    public Result<List<SysCategory>> categories() {
        return Result.success(taskService.categories());
    }

    @Operation(summary = "全部技能标签")
    @GetMapping({"/tasks/tags", "/task/tags"})
    public Result<List<String>> tags() {
        return Result.success(taskService.allTags());
    }

    @Operation(summary = "任务详情")
    @GetMapping({"/tasks/{id}", "/task/{id}"})
    public Result<RewardTask> detail(@PathVariable String id) {
        return Result.success(taskService.detail(id));
    }

    @Operation(summary = "发布悬赏")
    @PostMapping({"/tasks", "/task"})
    public Result<RewardTask> create(@RequestBody RewardTask payload) {
        return Result.success("task.published", taskService.create(payload, CurrentUser.get()));
    }

    @Operation(summary = "修改悬赏")
    @PutMapping({"/tasks/{id}", "/task/{id}"})
    public Result<RewardTask> update(@PathVariable String id, @RequestBody RewardTask payload) {
        return Result.success("task.updated", taskService.update(id, payload));
    }

    @Operation(summary = "删除悬赏")
    @DeleteMapping({"/tasks/{id}", "/task/{id}"})
    public Result<Void> delete(@PathVariable String id) {
        taskService.delete(id);
        return Result.success();
    }
}
