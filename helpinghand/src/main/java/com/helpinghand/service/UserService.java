package com.helpinghand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.helpinghand.common.BusinessException;
import com.helpinghand.common.IdGenerator;
import com.helpinghand.common.LangTags;
import com.helpinghand.entity.SysUser;
import com.helpinghand.entity.UserSkill;
import com.helpinghand.mapper.SysUserMapper;
import com.helpinghand.mapper.UserSkillMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户模块：登录信息、列表、详情、修改、技能标签、注册。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final UserSkillMapper userSkillMapper;

    public SysUser getById(String id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "user.notFound");
        }
        user.setSkills(skillsOf(id));
        user.setLangTags(LangTags.split(user.getLangTagsText()));
        return user;
    }

    public List<SysUser> list(String keyword, String role, String status) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String key = keyword.trim();
            wrapper.and(w -> w.like(SysUser::getName, key)
                    .or().like(SysUser::getId, key)
                    .or().like(SysUser::getPhone, key)
                    .or().like(SysUser::getCommunity, key)
                    .or().like(SysUser::getAccount, key));
        }
        if (role != null && !role.isBlank() && !"全部".equals(role)) {
            wrapper.eq(SysUser::getRole, role);
        }
        if (status != null && !status.isBlank() && !"全部".equals(status)) {
            wrapper.eq(SysUser::getStatus, status);
        }
        wrapper.orderByAsc(SysUser::getId);
        List<SysUser> users = userMapper.selectList(wrapper);
        users.forEach(user -> {
            user.setSkills(skillsOf(user.getId()));
            user.setLangTags(LangTags.split(user.getLangTagsText()));
        });
        return users;
    }

    @Transactional
    public SysUser update(String id, SysUser payload) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "user.notFound");
        }
        if (payload.getName() != null && !payload.getName().isBlank()) {
            existing.setName(payload.getName().trim());
        }
        if (payload.getPhone() != null) {
            existing.setPhone(payload.getPhone());
        }
        if (payload.getCommunity() != null) {
            existing.setCommunity(payload.getCommunity());
        }
        if (payload.getIntro() != null) {
            existing.setIntro(payload.getIntro());
        }
        if (payload.getStatus() != null) {
            existing.setStatus(payload.getStatus());
        }
        if (payload.getMainCategory() != null) {
            existing.setMainCategory(payload.getMainCategory());
        }
        // 个人常用沟通语言偏好：用户自由填写，规范化校验后逗号分隔落库
        if (payload.getLangTags() != null) {
            existing.setLangTagsText(LangTags.join(LangTags.normalize(payload.getLangTags())));
        }
        existing.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(existing);

        if (payload.getSkills() != null) {
            userSkillMapper.delete(new LambdaQueryWrapper<UserSkill>().eq(UserSkill::getUserId, id));
            saveSkills(id, payload.getSkills());
        }
        return getById(id);
    }

    @Transactional
    public SysUser register(SysUser payload) {
        if (payload.getAccount() == null || payload.getAccount().isBlank()) {
            throw new BusinessException("user.accountRequired");
        }
        String account = payload.getAccount().trim();
        if (!account.matches("[A-Za-z0-9_]{3,20}")) {
            throw new BusinessException("user.accountInvalid");
        }
        if (payload.getPassword() == null || payload.getPassword().isBlank()) {
            throw new BusinessException("user.passwordRequired");
        }
        if (payload.getPassword().length() < 6 || payload.getPassword().length() > 20) {
            throw new BusinessException("user.passwordLength");
        }
        String registerName = payload.getName() == null ? "" : payload.getName().trim();
        if (!registerName.isEmpty() && (registerName.length() < 2 || registerName.length() > 20)) {
            throw new BusinessException("user.nameLength");
        }
        String registerPhone = payload.getPhone() == null ? "" : payload.getPhone().trim();
        if (!registerPhone.isEmpty() && !registerPhone.matches("1[3-9]\\d{9}")) {
            throw new BusinessException("user.phoneInvalid");
        }
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getAccount, account));
        if (exists != null && exists > 0) {
            throw new BusinessException("user.accountExists");
        }
        SysUser user = new SysUser();
        user.setId(IdGenerator.userId());
        user.setAccount(payload.getAccount().trim());
        user.setPassword(payload.getPassword());
        user.setName(payload.getName() == null || payload.getName().isBlank() ? payload.getAccount() : payload.getName());
        user.setAvatar(user.getName().substring(0, 1));
        user.setPhone(payload.getPhone());
        user.setCommunity(payload.getCommunity() == null ? "阳光社区" : payload.getCommunity());
        user.setRole("普通用户");
        user.setRating(new BigDecimal("5.0"));
        user.setHelpedCount(0);
        user.setPublishedCount(0);
        user.setStatus("正常");
        user.setJoinDate(LocalDate.now());
        user.setMainCategory(payload.getMainCategory() == null ? "其他帮助" : payload.getMainCategory());
        user.setDistanceKm(new BigDecimal("1.00"));
        user.setIdleStatus("空闲");
        user.setCompletedRate(100);
        user.setResponseTime("平均 15 分钟响应");
        user.setLangTagsText(LangTags.join(LangTags.normalize(payload.getLangTags())));
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
        if (payload.getSkills() != null) {
            saveSkills(user.getId(), payload.getSkills());
        }
        return getById(user.getId());
    }

    public List<String> skillsOf(String userId) {
        return userSkillMapper.selectList(new LambdaQueryWrapper<UserSkill>()
                        .eq(UserSkill::getUserId, userId)
                        .orderByAsc(UserSkill::getSortNo))
                .stream().map(UserSkill::getSkillName).collect(Collectors.toList());
    }

    public List<String> allSkillNames() {
        return userSkillMapper.selectList(new LambdaQueryWrapper<UserSkill>().orderByAsc(UserSkill::getSortNo))
                .stream().map(UserSkill::getSkillName).distinct().collect(Collectors.toList());
    }

    @Transactional
    public void saveSkills(String userId, List<String> skills) {
        List<String> cleaned = skills == null ? new ArrayList<>()
                : skills.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().toList();
        int sort = 1;
        for (String skill : cleaned) {
            UserSkill entity = new UserSkill();
            entity.setUserId(userId);
            entity.setSkillName(skill);
            entity.setSortNo(sort++);
            userSkillMapper.insert(entity);
        }
    }

    public void increasePublishedCount(String userId) {
        SysUser user = userMapper.selectById(userId);
        if (user != null) {
            user.setPublishedCount((user.getPublishedCount() == null ? 0 : user.getPublishedCount()) + 1);
            userMapper.updateById(user);
        }
    }
}
