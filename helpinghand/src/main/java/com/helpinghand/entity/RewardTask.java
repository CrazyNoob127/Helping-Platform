package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 悬赏任务，字段与前端 HelpTask 完全对应。
 */
@Data
@TableName("reward_task")
@Schema(description = "悬赏任务")
public class RewardTask {

    @TableId(type = IdType.INPUT)
    private String id;

    private String title;

    private String category;

    private String location;

    private String community;

    private String distance;

    private BigDecimal reward;

    private String deadline;

    private String urgency;

    private String avatar;

    private String publisher;

    private String publisherId;

    private String description;

    /** 数据库中的逗号分隔标签，不直接返回给前端 */
    @JsonIgnore
    @TableField("tags")
    private String tagsText;

    /** 前端使用的标签数组 */
    @TableField(exist = false)
    private List<String> tags;

    /** 数据库中的逗号分隔沟通语言标签（用户自由填写），不直接返回给前端 */
    @JsonIgnore
    @TableField("lang_tags")
    private String langTagsText;

    /** 前端使用的沟通语言标签数组（用户原文，最多 5 个；未填写时为空数组） */
    @TableField(exist = false)
    private List<String> langTags;

    private String createdAt;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime completedTime;

    private LocalDateTime updateTime;
}
