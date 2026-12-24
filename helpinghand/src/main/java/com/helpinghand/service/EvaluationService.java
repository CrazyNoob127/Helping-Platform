package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.CurrentUser;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.dto.EvaluationRequest;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.UserEvaluation;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.UserEvaluationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价模块：提交评价、按用户查询、管理端列表。
 */
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final UserEvaluationMapper evaluationMapper;
    private final SysUserMapper userMapper;
    private final RewardTaskMapper taskMapper;

    @Transactional
    public UserEvaluation submit(EvaluationRequest request) {
        if (request.getRevieweeId() == null || request.getRevieweeId().isBlank()) {
            throw new BusinessException("evaluation.revieweeRequired");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new BusinessException("evaluation.ratingRange");
        }
        SysUser reviewer = userMapper.selectById(
                request.getReviewerId() == null ? CurrentUser.get() : request.getReviewerId());
        SysUser reviewee = userMapper.selectById(request.getRevieweeId());
        if (reviewee == null) {
            throw new BusinessException(404, "evaluation.revieweeNotFound");
        }
        String taskTitle = request.getTaskTitle();
        if ((taskTitle == null || taskTitle.isBlank()) && request.getTaskId() != null) {
            RewardTask task = taskMapper.selectById(request.getTaskId());
            taskTitle = task == null ? null : task.getTitle();
        }

        LocalDateTime now = LocalDateTime.now();
        UserEvaluation evaluation = new UserEvaluation();
        evaluation.setId(IdGenerator.evaluationId());
        evaluation.setTaskId(request.getTaskId());
        evaluation.setTaskTitle(taskTitle);
        evaluation.setReviewerId(reviewer == null ? CurrentUser.get() : reviewer.getId());
        evaluation.setReviewer(reviewer == null ? "匿名用户" : reviewer.getName());
        evaluation.setRevieweeId(reviewee.getId());
        evaluation.setReviewee(reviewee.getName());
        evaluation.setRating(request.getRating());
        evaluation.setContent(request.getContent());
        evaluation.setDate(IdGenerator.minuteText(now));
        evaluation.setCreateTime(now);
        evaluationMapper.insert(evaluation);

        // 用最新平均分更新用户评分，供后续匹配使用
        List<UserEvaluation> all = evaluationMapper.selectList(new LambdaQueryWrapper<UserEvaluation>()
                .eq(UserEvaluation::getRevieweeId, reviewee.getId()));
        double avg = all.stream().mapToInt(UserEvaluation::getRating).average().orElse(5.0);
        reviewee.setRating(BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP));
        userMapper.updateById(reviewee);
        return evaluation;
    }

    public List<UserEvaluation> list(String revieweeId, String reviewerId) {
        LambdaQueryWrapper<UserEvaluation> wrapper = new LambdaQueryWrapper<>();
        if (revieweeId != null && !revieweeId.isBlank()) {
            wrapper.eq(UserEvaluation::getRevieweeId, revieweeId);
        }
        if (reviewerId != null && !reviewerId.isBlank()) {
            wrapper.eq(UserEvaluation::getReviewerId, reviewerId);
        }
        wrapper.orderByDesc(UserEvaluation::getCreateTime);
        return evaluationMapper.selectList(wrapper);
    }

    public List<UserEvaluation> all() {
        return evaluationMapper.selectList(new LambdaQueryWrapper<UserEvaluation>()
                .orderByDesc(UserEvaluation::getCreateTime));
    }

    /** 管理端核验评价：把 verified 置为 1 */
    public UserEvaluation verify(String id) {
        UserEvaluation evaluation = evaluationMapper.selectById(id);
        if (evaluation == null) {
            throw new BusinessException(404, "evaluation.notFound");
        }
        evaluation.setVerified(1);
        evaluationMapper.updateById(evaluation);
        return evaluation;
    }
}
