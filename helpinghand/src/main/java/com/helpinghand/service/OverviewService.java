package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.Messages;
import com.helpinghand.dto.OverviewVO;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysMessage;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.UserEvaluation;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.SysMessageMapper;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.UserEvaluationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 登录页与首页的公开概览：统计数字、最近动态、平台公告，全部实时查库。
 */
@Service
@RequiredArgsConstructor
public class OverviewService {

    private static final Pattern MINUTES = Pattern.compile("(\\d+)\\s*分钟");
    private static final Pattern KM = Pattern.compile("([\\d.]+)\\s*km");

    private final AdminService adminService;
    private final SysUserMapper userMapper;
    private final RewardTaskMapper taskMapper;
    private final UserEvaluationMapper evaluationMapper;
    private final SysMessageMapper messageMapper;

    public OverviewVO overview() {
        OverviewVO vo = new OverviewVO();
        vo.setSummary(adminService.summary());

        List<SysUser> users = userMapper.selectList(null);
        vo.setAvgResponseMinutes(averageResponseMinutes(users));

        List<RewardTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<RewardTask>()
                .eq(RewardTask::getStatus, "招募中"));
        vo.setNearestDistanceKm(nearestDistance(tasks));

        vo.setActivities(activities());
        vo.setAnnouncements(announcements());
        return vo;
    }

    /** 用户响应时间形如「平均 6 分钟响应」，这里求平台平均值 */
    private Integer averageResponseMinutes(List<SysUser> users) {
        List<Integer> minutes = new ArrayList<>();
        for (SysUser user : users) {
            if (user.getResponseTime() == null) {
                continue;
            }
            Matcher matcher = MINUTES.matcher(user.getResponseTime());
            if (matcher.find()) {
                minutes.add(Integer.parseInt(matcher.group(1)));
            }
        }
        if (minutes.isEmpty()) {
            return null;
        }
        return (int) Math.round(minutes.stream().mapToInt(Integer::intValue).average().orElse(0));
    }

    /** 招募中任务里最近的距离，用于首页「最近 xx」文案 */
    private Double nearestDistance(List<RewardTask> tasks) {
        Double min = null;
        for (RewardTask task : tasks) {
            if (task.getDistance() == null) {
                continue;
            }
            Matcher matcher = KM.matcher(task.getDistance());
            if (!matcher.find()) {
                continue;
            }
            double km = Double.parseDouble(matcher.group(1));
            if (min == null || km < min) {
                min = km;
            }
        }
        return min == null ? null : Math.round(min * 100) / 100.0;
    }

    /** 最新互助动态：按时间倒序取最近 4 条评价 */
    private List<Map<String, Object>> activities() {
        List<UserEvaluation> evaluations = evaluationMapper.selectList(
                new LambdaQueryWrapper<UserEvaluation>()
                        .orderByDesc(UserEvaluation::getCreateTime)
                        .last("limit 4"));
        List<Map<String, Object>> list = new ArrayList<>();
        for (UserEvaluation evaluation : evaluations) {
            Map<String, Object> item = new LinkedHashMap<>();
            String reviewer = evaluation.getReviewer() == null
                    ? Messages.t("overview.neighbor") : evaluation.getReviewer();
            item.put("name", reviewer);
            item.put("avatar", reviewer.substring(0, 1));
            item.put("action", Messages.t("overview.actionCompleted", evaluation.getTaskTitle()));
            String content = evaluation.getContent() == null ? "" : evaluation.getContent();
            int limit = Messages.isEnglish() ? 48 : 18;
            if (content.length() > limit) {
                content = content.substring(0, limit) + "…";
            }
            item.put("task", Messages.t("overview.ratingMeta", evaluation.getRating(), content));
            item.put("time", evaluation.getDate());
            list.add(item);
        }
        return list;
    }

    /** 平台公告：取最新 3 条系统类消息 */
    private List<Map<String, Object>> announcements() {
        List<SysMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getType, "system")
                .orderByDesc(SysMessage::getCreateTime)
                .last("limit 3"));
        List<Map<String, Object>> list = new ArrayList<>();
        for (SysMessage message : messages) {
            Map<String, Object> item = new LinkedHashMap<>();
            String content = message.getContent() == null ? "" : message.getContent();
            item.put("tag", message.getTaskTitle() == null ? Messages.t("overview.noticeTag") : message.getTaskTitle());
            int limit = Messages.isEnglish() ? 60 : 24;
            item.put("title", content.length() > limit ? content.substring(0, limit) + "…" : content);
            item.put("summary", message.getContent());
            item.put("date", message.getTimeLabel());
            list.add(item);
        }
        return list;
    }
}
