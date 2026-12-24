package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户实体，字段与前端 AdminUser / Profile 页面对应。
 */
@Data
@TableName("sys_user")
@Schema(description = "用户信息")
public class SysUser {

    @TableId(type = IdType.INPUT)
    private String id;

    private String account;

    @JsonIgnore
    private String password;

    private String name;

    private String avatar;

    private String phone;

    private String community;

    private String role;

    private BigDecimal rating;

    private Integer helpedCount;

    private Integer publishedCount;

    private String status;

    private String intro;

    private LocalDate joinDate;

    /** 擅长分类，用于匹配算法 */
    private String mainCategory;

    /** 模拟距离（公里），不接入地图 API */
    private BigDecimal distanceKm;

    /** 空闲状态：空闲 / 忙碌 */
    private String idleStatus;

    /** 历史完成率（%） */
    private Integer completedRate;

    private String responseTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableField(exist = false)
    private List<String> skills;

    /** 数据库中的逗号分隔常用沟通语言标签（个人语言偏好，用户自由填写），不直接返回给前端 */
    @JsonIgnore
    @TableField("lang_tags")
    private String langTagsText;

    /** 前端使用的沟通语言标签数组（用户原文；未填写时为空数组） */
    @TableField(exist = false)
    private List<String> langTags;
}
