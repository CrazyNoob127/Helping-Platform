package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.dto.MatchCandidate;
import com.helpinghand.dto.MatchRequest;
import com.helpinghand.dto.MatchResult;
import com.helpinghand.entity.MatchRecord;
import com.helpinghand.entity.MatchRecordItem;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysUser;
import com.helpinghand.mapper.MatchRecordItemMapper;
import com.helpinghand.mapper.MatchRecordMapper;
import com.helpinghand.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 智能匹配模块（模拟算法）：
 * 综合得分 = 模拟距离 35% + 技能匹配 30% + 用户评价 15% + 历史完成率 10% + 空闲状态 10%。
 * 不使用真实 AI、地图或 GPS，距离来自 sys_user.distance_km 预设值。
 */
@Service
@RequiredArgsConstructor
public class MatchService {

    private final SysUserMapper userMapper;
    private final MatchRecordMapper matchRecordMapper;
    private final MatchRecordItemMapper matchRecordItemMapper;
    private final UserService userService;
    private final TaskService taskService;
    private final ConfigService configService;

    /** 最高分达到该值即视为「首选帮助者」 */
    private static final int FIRST_PICK_SCORE = 88;

    @Transactional
    public MatchResult run(MatchRequest request) {
        if (request.getTaskId() == null || request.getTaskId().isBlank()) {
            throw new BusinessException("请选择要匹配的悬赏任务");
        }
        RewardTask task = taskService.detail(request.getTaskId());
        double maxDistance = request.getMaxDistance() == null ? 3.0 : request.getMaxDistance();
        double[] weights = configService.weights();
        int threshold = configService.matchThreshold();

        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .ne(SysUser::getRole, "管理员")
                .eq(SysUser::getStatus, "正常"));

        List<MatchCandidate> candidates = new ArrayList<>();
        for (SysUser user : users) {
            double distanceKm = user.getDistanceKm() == null ? 2.0 : user.getDistanceKm().doubleValue();
            if (distanceKm > maxDistance) {
                continue;
            }
            List<String> skills = userService.skillsOf(user.getId());
            MatchCandidate candidate = score(task, user, skills, distanceKm, weights);
            // 低于管理端配置阈值的候选人不推荐
            if (candidate.getScore() < threshold) {
                continue;
            }
            candidates.add(candidate);
        }
        candidates.sort(Comparator.comparing(MatchCandidate::getScore).reversed());
        if (candidates.size() > 8) {
            candidates = new ArrayList<>(candidates.subList(0, 8));
        }

        int best = candidates.isEmpty() ? 0 : candidates.get(0).getScore();
        int average = candidates.isEmpty() ? 0
                : (int) Math.round(candidates.stream().mapToInt(MatchCandidate::getScore).average().orElse(0));

        MatchRecord record = new MatchRecord();
        record.setId(IdGenerator.matchId());
        record.setTaskId(task.getId());
        record.setTaskTitle(task.getTitle());
        record.setCategory(task.getCategory());
        record.setCandidates(candidates.size());
        record.setBestScore(best);
        record.setResult(candidates.isEmpty() ? "匹配中" : (best >= FIRST_PICK_SCORE ? "已匹配" : "匹配中"));
        LocalDateTime now = LocalDateTime.now();
        record.setCreatedAt(IdGenerator.minuteText(now));
        record.setCreateTime(now);
        matchRecordMapper.insert(record);

        int sort = 1;
        for (MatchCandidate candidate : candidates) {
            MatchRecordItem item = new MatchRecordItem();
            item.setRecordId(record.getId());
            item.setUserId(candidate.getId());
            item.setName(candidate.getName());
            item.setAvatar(candidate.getAvatar());
            item.setScore(candidate.getScore());
            item.setDistance(candidate.getDistance());
            item.setDistanceKm(BigDecimal.valueOf(candidate.getDistanceKm()));
            item.setSkillScore(candidate.getSkillScore());
            item.setCreditScore(candidate.getCreditScore());
            item.setReasons(String.join("；", candidate.getReasons()));
            item.setSortNo(sort++);
            matchRecordItemMapper.insert(item);
        }

        MatchResult result = new MatchResult();
        result.setRecordId(record.getId());
        result.setTaskId(task.getId());
        result.setTaskTitle(task.getTitle());
        result.setMaxDistance(maxDistance);
        result.setBestScore(best);
        result.setAverageScore(average);
        result.setCandidates(candidates);
        return result;
    }

    /**
     * 单个候选人的评分计算。
     */
    private MatchCandidate score(RewardTask task, SysUser user, List<String> skills,
                                 double distanceKm, double[] weights) {
        int distanceScore = (int) Math.round(100 - distanceKm * 22);
        distanceScore = Math.max(20, Math.min(100, distanceScore));

        int skillScore = 40;
        if (task.getCategory() != null && task.getCategory().equals(user.getMainCategory())) {
            skillScore += 30;
        }
        List<String> taskTags = task.getTags() == null ? new ArrayList<>() : task.getTags();
        int matchedSkills = 0;
        for (String skill : skills) {
            boolean matched = taskTags.stream().anyMatch(tag -> tag.contains(skill) || skill.contains(tag))
                    || (task.getTitle() != null && task.getTitle().contains(skill));
            if (matched) {
                matchedSkills++;
                skillScore += 25;
            }
        }
        skillScore = Math.min(100, skillScore);

        double rating = user.getRating() == null ? 4.5 : user.getRating().doubleValue();
        int creditScore = (int) Math.round(rating / 5.0 * 100);
        int completionScore = user.getCompletedRate() == null ? 90 : user.getCompletedRate();
        int idleScore = "空闲".equals(user.getIdleStatus()) ? 100 : 55;

        // 权重来自 sys_config，管理端「系统设置」保存后即时生效
        int total = (int) Math.round(distanceScore * weights[0] / 100
                + skillScore * weights[1] / 100
                + creditScore * weights[2] / 100
                + completionScore * weights[3] / 100
                + idleScore * weights[4] / 100);
        total = Math.max(30, Math.min(99, total));

        List<String> reasons = new ArrayList<>();
        if (distanceKm <= 1.0) {
            reasons.add("距离 " + trimDistance(distanceKm) + " km，通勤成本低");
        } else if (distanceKm <= 2.0) {
            reasons.add("距离 " + trimDistance(distanceKm) + " km，在可接受范围");
        }
        if (matchedSkills > 0) {
            reasons.add("技能与任务高度匹配");
        } else if (task.getCategory() != null && task.getCategory().equals(user.getMainCategory())) {
            reasons.add("擅长" + user.getMainCategory() + "类任务");
        }
        if (rating >= 4.8) {
            reasons.add("历史评分 " + rating + " 分");
        }
        if (completionScore >= 95) {
            reasons.add("历史完成率 " + completionScore + "%");
        }
        if ("空闲".equals(user.getIdleStatus())) {
            reasons.add("当前空闲，可立即接单");
        }
        if (reasons.isEmpty()) {
            reasons.add("社区内的热心邻居");
        }

        MatchCandidate candidate = new MatchCandidate();
        candidate.setId(user.getId());
        candidate.setName(user.getName());
        candidate.setAvatar(user.getAvatar());
        candidate.setCategory(user.getMainCategory());
        candidate.setSkills(skills);
        candidate.setDistance(trimDistance(distanceKm) + " km");
        candidate.setDistanceKm(distanceKm);
        candidate.setRating(rating);
        candidate.setHelpedCount(user.getHelpedCount() == null ? 0 : user.getHelpedCount());
        candidate.setResponseTime(user.getResponseTime());
        candidate.setIntro(user.getIntro());
        candidate.setScore(total);
        candidate.setSkillScore(skillScore);
        candidate.setCreditScore(creditScore);
        candidate.setDistanceScore(distanceScore);
        candidate.setReasons(reasons.stream().limit(3).collect(Collectors.toList()));
        return candidate;
    }

    private String trimDistance(double distanceKm) {
        return BigDecimal.valueOf(distanceKm).stripTrailingZeros().toPlainString();
    }

    /**
     * 管理端：匹配记录列表（含推荐明细）。
     */
    public List<MatchRecord> records() {
        List<MatchRecord> records = matchRecordMapper.selectList(
                new LambdaQueryWrapper<MatchRecord>().orderByDesc(MatchRecord::getCreateTime));
        for (MatchRecord record : records) {
            List<MatchRecordItem> items = matchRecordItemMapper.selectList(
                    new LambdaQueryWrapper<MatchRecordItem>()
                            .eq(MatchRecordItem::getRecordId, record.getId())
                            .orderByAsc(MatchRecordItem::getSortNo));
            record.setRecommended(items);
        }
        return records;
    }
}
