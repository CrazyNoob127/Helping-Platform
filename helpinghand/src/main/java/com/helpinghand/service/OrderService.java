package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.EnumLabels;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.dto.OrderRequest;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.TaskOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单模块：接单、开始、提交完成、确认完成、我的订单。
 * 状态流转：进行中 -> 待处理（等待委托方确认） -> 已完成；任意阶段可取消。
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final TaskOrderMapper orderMapper;
    private final RewardTaskMapper taskMapper;
    private final SysUserMapper userMapper;

    public List<TaskOrder> list(String status) {
        LambdaQueryWrapper<TaskOrder> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"全部".equals(status)) {
            wrapper.eq(TaskOrder::getStatus, status);
        }
        wrapper.orderByDesc(TaskOrder::getCreateTime);
        return orderMapper.selectList(wrapper);
    }

    public TaskOrder detail(String id) {
        TaskOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(404, "order.notFound");
        }
        return order;
    }

    @Transactional
    public TaskOrder accept(OrderRequest request) {
        if (request.getTaskId() == null || request.getTaskId().isBlank()) {
            throw new BusinessException("order.taskRequired");
        }
        String helperId = request.getHelperId() == null || request.getHelperId().isBlank()
                ? CurrentUser.get() : request.getHelperId();
        RewardTask task = taskMapper.selectById(request.getTaskId());
        if (task == null) {
            throw new BusinessException(404, "task.notFound");
        }
        if ("已完成".equals(task.getStatus()) || "已关闭".equals(task.getStatus())) {
            throw new BusinessException("order.taskClosed");
        }
        // 前端只在「招募中」时放开接单按钮，这里做一次服务端校验，避免并发/重复接单
        if (!"招募中".equals(task.getStatus())) {
            throw new BusinessException("order.taskTaken", EnumLabels.status(task.getStatus()));
        }
        if (helperId.equals(task.getPublisherId())) {
            throw new BusinessException("order.cannotAcceptOwn");
        }
        Long exists = orderMapper.selectCount(new LambdaQueryWrapper<TaskOrder>()
                .eq(TaskOrder::getTaskId, task.getId())
                .eq(TaskOrder::getHelperId, helperId)
                .ne(TaskOrder::getStatus, "已取消"));
        if (exists != null && exists > 0) {
            throw new BusinessException("order.alreadyAccepted");
        }
        SysUser helper = userMapper.selectById(helperId);
        if (helper == null) {
            throw new BusinessException("order.helperNotFound");
        }

        LocalDateTime now = LocalDateTime.now();
        TaskOrder order = new TaskOrder();
        order.setId(IdGenerator.orderId());
        order.setTaskId(task.getId());
        order.setTaskTitle(task.getTitle());
        order.setClientId(task.getPublisherId());
        order.setClient(task.getPublisher());
        order.setHelperId(helperId);
        order.setHelper(helper.getName());
        order.setAmount(task.getReward());
        order.setStatus("进行中");
        order.setCreatedAt(IdGenerator.minuteText(now));
        order.setFinishedAt("-");
        order.setCreateTime(now);
        order.setUpdateTime(now);
        orderMapper.insert(order);

        task.setStatus("进行中");
        task.setUpdateTime(now);
        taskMapper.updateById(task);
        return order;
    }

    @Transactional
    public TaskOrder start(String id) {
        TaskOrder order = detail(id);
        if ("已完成".equals(order.getStatus()) || "已取消".equals(order.getStatus())) {
            throw new BusinessException("order.orderClosed");
        }
        order.setStatus("进行中");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(order);
        updateTaskStatus(order.getTaskId(), "进行中");
        return order;
    }

    @Transactional
    public TaskOrder submit(String id) {
        TaskOrder order = detail(id);
        if ("已完成".equals(order.getStatus())) {
            throw new BusinessException("order.orderCompleted");
        }
        order.setStatus("待处理");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(order);
        return order;
    }

    @Transactional
    public TaskOrder confirm(String id) {
        TaskOrder order = detail(id);
        if ("已完成".equals(order.getStatus())) {
            return order;
        }
        LocalDateTime now = LocalDateTime.now();
        order.setStatus("已完成");
        order.setFinishedAt(IdGenerator.minuteText(now));
        order.setUpdateTime(now);
        orderMapper.updateById(order);

        RewardTask task = taskMapper.selectById(order.getTaskId());
        if (task != null) {
            task.setStatus("已完成");
            task.setCompletedTime(now);
            task.setUpdateTime(now);
            taskMapper.updateById(task);
        }
        SysUser helper = userMapper.selectById(order.getHelperId());
        if (helper != null) {
            helper.setHelpedCount((helper.getHelpedCount() == null ? 0 : helper.getHelpedCount()) + 1);
            userMapper.updateById(helper);
        }
        return order;
    }

    @Transactional
    public TaskOrder cancel(String id) {
        TaskOrder order = detail(id);
        if ("已完成".equals(order.getStatus())) {
            throw new BusinessException("order.cannotCancelCompleted");
        }
        order.setStatus("已取消");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(order);
        RewardTask task = taskMapper.selectById(order.getTaskId());
        if (task != null && !"已完成".equals(task.getStatus())) {
            task.setStatus("招募中");
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
        }
        return order;
    }

    /**
     * 按任务 + 当前用户定位订单，方便前端「完成任务 / 放弃任务」直接调用。
     */
    public TaskOrder findByTask(String taskId, String helperId) {
        List<TaskOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<TaskOrder>()
                .eq(TaskOrder::getTaskId, taskId)
                .eq(TaskOrder::getHelperId, helperId)
                .ne(TaskOrder::getStatus, "已取消")
                .orderByDesc(TaskOrder::getCreateTime));
        if (orders.isEmpty()) {
            throw new BusinessException(404, "order.notAccepted");
        }
        return orders.get(0);
    }

    public List<TaskOrder> myOrders(String userId, String role) {
        LambdaQueryWrapper<TaskOrder> wrapper = new LambdaQueryWrapper<>();
        if ("client".equals(role)) {
            wrapper.eq(TaskOrder::getClientId, userId);
        } else if ("helper".equals(role)) {
            wrapper.eq(TaskOrder::getHelperId, userId);
        } else {
            wrapper.and(w -> w.eq(TaskOrder::getClientId, userId).or().eq(TaskOrder::getHelperId, userId));
        }
        wrapper.orderByDesc(TaskOrder::getCreateTime);
        return orderMapper.selectList(wrapper);
    }

    private void updateTaskStatus(String taskId, String status) {
        RewardTask task = taskMapper.selectById(taskId);
        if (task != null) {
            task.setStatus(status);
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
        }
    }
}
