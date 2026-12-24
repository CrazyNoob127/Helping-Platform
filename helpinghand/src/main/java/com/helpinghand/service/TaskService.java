package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.common.LangTags;
import com.helpinghand.common.PageResult;
import com.helpinghand.dto.TaskQuery;
import com.helpinghand.entity.RewardTask;
import com.helpinghand.entity.SysCategory;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.TaskOrder;
import com.helpinghand.mapper.RewardTaskMapper;
import com.helpinghand.mapper.SysCategoryMapper;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.TaskOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 悬赏任务模块：列表、详情、发布、修改、删除、筛选、我的任务。
 */
@Service
@RequiredArgsConstructor
public class TaskService {

    private final RewardTaskMapper taskMapper;
    private final TaskOrderMapper orderMapper;
    private final SysCategoryMapper categoryMapper;
    private final SysUserMapper userMapper;
    private final UserService userService;

    public PageResult<RewardTask> page(TaskQuery query) {
        LambdaQueryWrapper<RewardTask> wrapper = new LambdaQueryWrapper<>();
        String keyword = query.getKeyword() == null ? "" : query.getKeyword().trim();
        if (!keyword.isEmpty()) {
            wrapper.and(w -> w.like(RewardTask::getTitle, keyword)
                    .or().like(RewardTask::getDescription, keyword)
                    .or().like(RewardTask::getPublisher, keyword)
                    .or().like(RewardTask::getId, keyword)
                    .or().like(RewardTask::getTagsText, keyword));
        }
        if (query.getCategory() != null && !query.getCategory().isBlank() && !"全部".equals(query.getCategory())) {
            wrapper.eq(RewardTask::getCategory, query.getCategory());
        }
        if (query.getCommunity() != null && !query.getCommunity().isBlank() && !"全部".equals(query.getCommunity())) {
            wrapper.like(RewardTask::getLocation, query.getCommunity());
        }
        if (query.getUrgency() != null && !query.getUrgency().isBlank() && !"全部".equals(query.getUrgency())) {
            wrapper.eq(RewardTask::getUrgency, query.getUrgency());
        }
        if (query.getStatus() != null && !query.getStatus().isBlank() && !"全部".equals(query.getStatus())) {
            wrapper.eq(RewardTask::getStatus, query.getStatus());
        }
        if (query.getPublisherId() != null && !query.getPublisherId().isBlank()) {
            wrapper.eq(RewardTask::getPublisherId, query.getPublisherId());
        }
        wrapper.orderByDesc(RewardTask::getCreateTime);
        List<RewardTask> all = taskMapper.selectList(wrapper);
        // 沟通语言筛选：自由文本，需要「包含任一 + 同义词」的宽松匹配，在内存中过滤后再分页（数据量小，行为可预测）
        if (query.getLangTag() != null && !query.getLangTag().isBlank() && !LangTags.queryTerms(query.getLangTag()).isEmpty()) {
            all = all.stream()
                    .filter(task -> LangTags.anyMatches(LangTags.split(task.getLangTagsText()), query.getLangTag()))
                    .collect(Collectors.toList());
        }
        all.forEach(this::fillTags);

        int page = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 50 : query.getPageSize();
        int from = Math.min((page - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());
        return PageResult.of(new ArrayList<>(all.subList(from, to)), all.size(), page, pageSize);
    }

    public RewardTask detail(String id) {
        RewardTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(404, "task.notFound");
        }
        fillTags(task);
        return task;
    }

    @Transactional
    public RewardTask create(RewardTask payload, String userId) {
        if (payload.getTitle() == null || payload.getTitle().isBlank()) {
            throw new BusinessException("task.titleRequired");
        }
        if (payload.getCategory() == null || payload.getCategory().isBlank()) {
            throw new BusinessException("task.categoryRequired");
        }
        SysUser publisher = userMapper.selectById(userId);
        if (publisher == null) {
            throw new BusinessException("task.loginRequired");
        }
        RewardTask task = new RewardTask();
        task.setId(IdGenerator.taskId());
        task.setTitle(payload.getTitle().trim());
        task.setCategory(payload.getCategory());
        String location = payload.getLocation() == null || payload.getLocation().isBlank()
                ? publisher.getCommunity() : payload.getLocation().trim();
        task.setLocation(location);
        // 前端地点格式为「社区 · 具体地址」，取前缀作为所属社区，保证按社区筛选/统计一致
        String community = publisher.getCommunity();
        if (location.contains("·")) {
            String prefix = location.substring(0, location.indexOf('·')).trim();
            if (!prefix.isEmpty()) {
                community = prefix;
            }
        }
        task.setCommunity(community);
        task.setDistance(publisher.getDistanceKm() == null ? "1.0 km" : publisher.getDistanceKm() + " km");
        task.setReward(payload.getReward() == null ? BigDecimal.ZERO : payload.getReward());
        task.setDeadline(payload.getDeadline() == null ? "时间待商议" : payload.getDeadline());
        task.setUrgency(payload.getUrgency() == null ? "普通" : payload.getUrgency());
        task.setPublisher(publisher.getName());
        task.setPublisherId(publisher.getId());
        task.setAvatar(publisher.getAvatar());
        task.setDescription(payload.getDescription());
        task.setTagsText(payload.getTags() == null || payload.getTags().isEmpty()
                ? task.getCategory() : String.join(",", payload.getTags()));
        // 沟通语言标签：用户自由填写，规范化校验后逗号分隔落库；未填写时存空串（返回空数组）
        task.setLangTagsText(LangTags.join(LangTags.normalize(payload.getLangTags())));
        task.setStatus("招募中");
        LocalDateTime now = LocalDateTime.now();
        task.setCreatedAt(IdGenerator.minuteText(now));
        task.setCreateTime(now);
        task.setUpdateTime(now);
        taskMapper.insert(task);

        publisher.setPublishedCount((publisher.getPublishedCount() == null ? 0 : publisher.getPublishedCount()) + 1);
        userMapper.updateById(publisher);
        fillTags(task);
        return task;
    }

    @Transactional
    public RewardTask update(String id, RewardTask payload) {
        RewardTask existing = taskMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "task.notFound");
        }
        if (payload.getTitle() != null && !payload.getTitle().isBlank()) {
            existing.setTitle(payload.getTitle().trim());
        }
        if (payload.getCategory() != null) {
            existing.setCategory(payload.getCategory());
        }
        if (payload.getLocation() != null) {
            existing.setLocation(payload.getLocation());
        }
        if (payload.getReward() != null) {
            existing.setReward(payload.getReward());
        }
        if (payload.getDeadline() != null) {
            existing.setDeadline(payload.getDeadline());
        }
        if (payload.getUrgency() != null) {
            existing.setUrgency(payload.getUrgency());
        }
        if (payload.getDescription() != null) {
            existing.setDescription(payload.getDescription());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
            if ("已完成".equals(payload.getStatus())) {
                existing.setCompletedTime(LocalDateTime.now());
            }
        }
        if (payload.getTags() != null) {
            existing.setTagsText(String.join(",", payload.getTags()));
        }
        if (payload.getLangTags() != null) {
            existing.setLangTagsText(LangTags.join(LangTags.normalize(payload.getLangTags())));
        }
        existing.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(existing);
        return detail(id);
    }

    @Transactional
    public void delete(String id) {
        RewardTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new BusinessException(404, "task.notFound");
        }
        Long activeOrders = orderMapper.selectCount(new LambdaQueryWrapper<TaskOrder>()
                .eq(TaskOrder::getTaskId, id)
                .eq(TaskOrder::getStatus, "进行中"));
        if (activeOrders != null && activeOrders > 0) {
            throw new BusinessException("task.hasActiveOrder");
        }
        taskMapper.deleteById(id);
        // 同步委托方的发布数，保证「用户管理 / 个人中心」与任务列表一致
        SysUser publisher = userMapper.selectById(task.getPublisherId());
        if (publisher != null && publisher.getPublishedCount() != null && publisher.getPublishedCount() > 0) {
            publisher.setPublishedCount(publisher.getPublishedCount() - 1);
            publisher.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(publisher);
        }
    }

    /**
     * 我的任务：published=我发布的，accepted=我承接的。
     */
    public List<RewardTask> myTasks(String userId, String type) {
        List<RewardTask> tasks;
        if ("accepted".equals(type)) {
            List<String> taskIds = orderMapper.selectList(new LambdaQueryWrapper<TaskOrder>()
                            .eq(TaskOrder::getHelperId, userId)
                            .ne(TaskOrder::getStatus, "已取消")
                            .orderByDesc(TaskOrder::getCreateTime))
                    .stream().map(TaskOrder::getTaskId).distinct().collect(Collectors.toList());
            tasks = taskIds.isEmpty() ? new ArrayList<>() : taskMapper.selectBatchIds(taskIds);
            tasks.sort((a, b) -> Integer.compare(taskIds.indexOf(a.getId()), taskIds.indexOf(b.getId())));
        } else {
            tasks = taskMapper.selectList(new LambdaQueryWrapper<RewardTask>()
                    .eq(RewardTask::getPublisherId, userId)
                    .orderByDesc(RewardTask::getCreateTime));
        }
        tasks.forEach(this::fillTags);
        return tasks;
    }

    /**
     * 分类列表，附带每个分类下的任务数量。
     */
    public List<SysCategory> categories() {
        List<SysCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<SysCategory>().orderByAsc(SysCategory::getSortNo));
        for (SysCategory category : categories) {
            Long count = taskMapper.selectCount(new LambdaQueryWrapper<RewardTask>()
                    .eq(RewardTask::getCategory, category.getName()));
            category.setCount(count == null ? 0L : count);
        }
        return categories;
    }

    public List<String> allTags() {
        return userService.allSkillNames();
    }

    public void fillTags(RewardTask task) {
        if (task.getTagsText() == null || task.getTagsText().isBlank()) {
            task.setTags(new ArrayList<>());
        } else {
            task.setTags(Arrays.stream(task.getTagsText().split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList()));
        }
        // 老数据没有 lang_tags 时返回空数组，不返回 null，前端统一显示「未指定」
        task.setLangTags(LangTags.split(task.getLangTagsText()));
    }
}
