package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.EnumLabels;
import com.helpinghand.common.Messages;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.dto.DashboardVO;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysCategory;
import com.helpinghand.entity.SysMessage;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.SysCategoryMapper;
import com.helpinghand.mapper.SysMessageMapper;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.TaskOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理端统计：用户/任务/订单总量、近七天趋势、分类与状态分布。
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");

    private final SysUserMapper userMapper;
    private final RewardTaskMapper taskMapper;
    private final TaskOrderMapper orderMapper;
    private final SysCategoryMapper categoryMapper;
    private final SysMessageMapper messageMapper;

    public DashboardVO dashboard() {
        List<SysUser> users = userMapper.selectList(null);
        List<RewardTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<RewardTask>()
                .orderByDesc(RewardTask::getCreateTime));
        List<TaskOrder> orders = orderMapper.selectList(null);

        long completed = tasks.stream().filter(t -> "已完成".equals(t.getStatus())).count();
        long doing = tasks.stream().filter(t -> "进行中".equals(t.getStatus())).count();
        long newTasks7 = tasks.stream()
                .filter(t -> t.getCreateTime() != null
                        && t.getCreateTime().toLocalDate().isAfter(LocalDate.now().minusDays(7)))
                .count();
        long done7 = tasks.stream()
                .filter(t -> t.getCompletedTime() != null
                        && t.getCompletedTime().toLocalDate().isAfter(LocalDate.now().minusDays(7)))
                .count();
        BigDecimal amount = tasks.stream()
                .map(t -> t.getReward() == null ? BigDecimal.ZERO : t.getReward())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        DashboardVO vo = new DashboardVO();

        List<Map<String, Object>> stats = new ArrayList<>();
        stats.add(stat("users", Messages.t("admin.stat.users"), format(users.size()), Messages.t("admin.stat.usersHint"), "User", "#2563EB", "#EFF6FF"));
        stats.add(stat("tasks", Messages.t("admin.stat.tasks"), format(tasks.size()), Messages.t("admin.stat.tasksHint", newTasks7), "Tickets", "#0D9488", "#F0FDFA"));
        stats.add(stat("done", Messages.t("admin.stat.done"), format(completed), Messages.t("admin.stat.doneHint", done7), "CircleCheck", "#10B981", "#ECFDF5"));
        stats.add(stat("doing", Messages.t("admin.stat.doing"), format(doing), Messages.t("admin.stat.doingHint"), "Loading", "#F59E0B", "#FFFBEB"));
        stats.add(stat("amount", Messages.t("admin.stat.amount"), format(amount.longValue()), Messages.t("admin.stat.amountHint", orders.size()), "Money", "#7C3AED", "#F5F3FF"));
        vo.setStats(stats);

        // 近七天发布量 / 完成量
        List<String> days = new ArrayList<>();
        List<Long> published = new ArrayList<>();
        List<Long> finished = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            days.add(day.format(DAY));
            published.add(tasks.stream()
                    .filter(t -> t.getCreateTime() != null && t.getCreateTime().toLocalDate().equals(day))
                    .count());
            finished.add(tasks.stream()
                    .filter(t -> t.getCompletedTime() != null && t.getCompletedTime().toLocalDate().equals(day))
                    .count());
        }
        Map<String, Object> trend = new LinkedHashMap<>();
        trend.put("days", days);
        trend.put("published", published);
        trend.put("completed", finished);
        vo.setTrend(trend);

        List<SysCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<SysCategory>().orderByAsc(SysCategory::getSortNo));
        List<Map<String, Object>> categoryStats = new ArrayList<>();
        for (SysCategory category : categories) {
            long count = tasks.stream().filter(t -> category.getName().equals(t.getCategory())).count();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", category.getName());
            item.put("value", count);
            categoryStats.add(item);
        }
        vo.setCategoryStats(categoryStats);

        Map<String, Object> completion = new LinkedHashMap<>();
        completion.put("labels", List.of(
                EnumLabels.status("已完成"),
                EnumLabels.status("进行中"),
                EnumLabels.status("待接单"),
                EnumLabels.status("已关闭")));
        completion.put("values", List.of(
                completed,
                doing,
                tasks.stream().filter(t -> "招募中".equals(t.getStatus())).count(),
                tasks.stream().filter(t -> "已关闭".equals(t.getStatus())).count()
        ));
        vo.setCompletionStats(completion);

        List<Map<String, Object>> latestTasks = tasks.stream().limit(5).map(task -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", task.getId());
            item.put("title", task.getTitle());
            item.put("publisher", task.getPublisher());
            item.put("category", EnumLabels.category(task.getCategory()));
            item.put("reward", task.getReward());
            item.put("status", EnumLabels.status(task.getStatus()));
            item.put("time", relativeTime(task.getCreateTime(), task.getCreatedAt()));
            return item;
        }).collect(Collectors.toList());
        vo.setLatestTasks(latestTasks);

        Map<String, Object> amountMap = new LinkedHashMap<>();
        amountMap.put("total", amount);
        amountMap.put("average", tasks.isEmpty() ? BigDecimal.ZERO
                : amount.divide(BigDecimal.valueOf(tasks.size()), 1, RoundingMode.HALF_UP));
        amountMap.put("pending", tasks.stream()
                .filter(t -> "进行中".equals(t.getStatus()) || "招募中".equals(t.getStatus()))
                .map(t -> t.getReward() == null ? BigDecimal.ZERO : t.getReward())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        amountMap.put("today", tasks.stream()
                .filter(t -> t.getCreateTime() != null && t.getCreateTime().toLocalDate().equals(LocalDate.now()))
                .map(t -> t.getReward() == null ? BigDecimal.ZERO : t.getReward())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        amountMap.put("orders", orders.size());
        vo.setAmount(amountMap);

        List<Map<String, Object>> orderStats = new ArrayList<>();
        for (String status : List.of("进行中", "待处理", "已完成", "已取消")) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", EnumLabels.status(status));
            item.put("value", orders.stream().filter(o -> status.equals(o.getStatus())).count());
            orderStats.add(item);
        }
        vo.setOrderStats(orderStats);
        vo.setSummary(summaryOf(users, tasks, orders));
        return vo;
    }

    /** 首页/登录页使用的轻量概览，避免为几个数字加载整个驾驶舱 */
    public Map<String, Object> summary() {
        return summaryOf(userMapper.selectList(null),
                taskMapper.selectList(null),
                orderMapper.selectList(null));
    }

    private Map<String, Object> summaryOf(List<SysUser> users, List<RewardTask> tasks, List<TaskOrder> orders) {
        long completed = tasks.stream().filter(t -> "已完成".equals(t.getStatus())).count();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("userCount", users.size());
        summary.put("taskCount", tasks.size());
        summary.put("recruitingCount", tasks.stream().filter(t -> "招募中".equals(t.getStatus())).count());
        summary.put("doingCount", tasks.stream().filter(t -> "进行中".equals(t.getStatus())).count());
        summary.put("completedCount", completed);
        summary.put("orderCount", orders.size());
        summary.put("completionRate", tasks.isEmpty() ? "0.0"
                : BigDecimal.valueOf(completed * 100.0 / tasks.size())
                        .setScale(1, RoundingMode.HALF_UP).toPlainString());
        summary.put("todayTaskCount", tasks.stream()
                .filter(t -> t.getCreateTime() != null && t.getCreateTime().toLocalDate().equals(LocalDate.now()))
                .count());
        return summary;
    }


    public SysUser updateUserStatus(String userId, String status) {
        if (status == null || status.isBlank()) {
            throw new BusinessException("admin.userStatusRequired");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "user.notFound");
        }
        user.setStatus(status);
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        return user;
    }

    public RewardTask updateTaskStatus(String taskId, String status) {
        if (status == null || status.isBlank()) {
            throw new BusinessException("admin.taskStatusRequired");
        }
        RewardTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException(404, "task.notFound");
        }
        task.setStatus(status);
        if ("已完成".equals(status)) {
            task.setCompletedTime(LocalDateTime.now());
        }
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        return task;
    }

    /**
     * 管理端修改自己的登录密码：校验原密码后直接更新 sys_user.password。
     */
    public Map<String, Object> changePassword(String userId, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.trim().length() < 6) {
            throw new BusinessException("admin.passwordTooShort");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "user.notFound");
        }
        if (oldPassword == null || !oldPassword.equals(user.getPassword())) {
            throw new BusinessException("admin.oldPasswordWrong");
        }
        user.setPassword(newPassword.trim());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("account", user.getAccount());
        result.put("updated", true);
        return result;
    }

    /**
     * 管理端给指定用户发一条系统提醒，写入 sys_message，用户消息中心可见。
     */
    public Map<String, Object> notifyUser(String userId, String content) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "user.notFound");
        }
        String text = content == null || content.isBlank()
                ? Messages.t("admin.notifyDefault")
                : content.trim();
        String conversationId = "SYS-" + userId;
        Long exists = messageMapper.selectCount(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getConversationId, conversationId));
        LocalDateTime now = LocalDateTime.now();
        SysMessage message = new SysMessage();
        message.setId(IdGenerator.messageId());
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setName("平台小助手");
        message.setAvatar("搭");
        message.setType("system");
        message.setTaskTitle("系统通知");
        message.setContent(text);
        message.setDirection("in");
        message.setIsRead(0);
        message.setTimeLabel(IdGenerator.minuteText(now));
        message.setCreateTime(now);
        message.setSortNo(exists == null ? 1 : exists.intValue() + 1);
        messageMapper.insert(message);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("messageId", message.getId());
        result.put("userName", user.getName());
        return result;
    }

    private Map<String, Object> stat(String key, String label, String value, String hint,
                                     String icon, String color, String bg) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("value", value);
        item.put("change", "");
        item.put("hint", hint);
        item.put("icon", icon);
        item.put("color", color);
        item.put("bg", bg);
        return item;
    }

    /** 数字加千分位，前端直接展示 */
    private String format(long value) {
        return String.format("%,d", value);
    }

    private String relativeTime(LocalDateTime time, String fallback) {
        if (time == null) {
            return fallback == null ? "-" : fallback;
        }
        Duration duration = Duration.between(time, LocalDateTime.now());
        long minutes = duration.toMinutes();
        if (minutes < 1) {
            return Messages.t("admin.time.justNow");
        }
        if (minutes < 60) {
            return Messages.t("admin.time.minutesAgo", minutes);
        }
        long hours = duration.toHours();
        if (hours < 24) {
            return Messages.t("admin.time.hoursAgo", hours);
        }
        return Messages.t("admin.time.daysAgo", duration.toDays());
    }
}
