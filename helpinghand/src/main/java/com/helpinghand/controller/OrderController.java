package com.helpinghand.controller;

import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.Result;
import com.helpinghand.dto.OrderRequest;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.service.OrderService;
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

@Tag(name = "订单", description = "接单、开始、提交完成、确认完成、我的订单")
@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "订单列表")
    @GetMapping("/list")
    public Result<List<TaskOrder>> list(@RequestParam(required = false) String status) {
        return Result.success(orderService.list(status));
    }

    @Operation(summary = "我的订单：role=client / helper")
    @GetMapping("/my")
    public Result<List<TaskOrder>> my(@RequestParam(defaultValue = "helper") String role) {
        return Result.success(orderService.myOrders(CurrentUser.get(), role));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/{id}")
    public Result<TaskOrder> detail(@PathVariable String id) {
        return Result.success(orderService.detail(id));
    }

    @Operation(summary = "接受任务（生成订单）")
    @PostMapping("/accept")
    public Result<TaskOrder> accept(@RequestBody OrderRequest request) {
        return Result.success("order.accepted", orderService.accept(request));
    }

    @Operation(summary = "开始任务")
    @PostMapping("/{id}/start")
    public Result<TaskOrder> start(@PathVariable String id) {
        return Result.success("order.started", orderService.start(id));
    }

    @Operation(summary = "提交任务完成（等待委托方确认）")
    @PostMapping("/{id}/submit")
    public Result<TaskOrder> submit(@PathVariable String id) {
        return Result.success("order.submitted", orderService.submit(id));
    }

    @Operation(summary = "委托方确认完成")
    @PostMapping("/{id}/confirm")
    public Result<TaskOrder> confirm(@PathVariable String id) {
        return Result.success("order.orderCompleted", orderService.confirm(id));
    }

    @Operation(summary = "取消订单")
    @PostMapping("/{id}/cancel")
    public Result<TaskOrder> cancel(@PathVariable String id) {
        return Result.success("order.cancelled", orderService.cancel(id));
    }

    @Operation(summary = "按任务提交完成（当前用户）")
    @PostMapping("/task/{taskId}/submit")
    public Result<TaskOrder> submitByTask(@PathVariable String taskId) {
        TaskOrder order = orderService.findByTask(taskId, CurrentUser.get());
        return Result.success("order.submitted", orderService.submit(order.getId()));
    }

    @Operation(summary = "按任务放弃任务（当前用户）")
    @PostMapping("/task/{taskId}/cancel")
    public Result<TaskOrder> cancelByTask(@PathVariable String taskId) {
        TaskOrder order = orderService.findByTask(taskId, CurrentUser.get());
        return Result.success("order.abandoned", orderService.cancel(order.getId()));
    }
}
