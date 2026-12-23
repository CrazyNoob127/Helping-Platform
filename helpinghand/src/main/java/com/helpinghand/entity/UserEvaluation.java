package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户评价，字段与前端 AdminEvaluation 对应。
 */
@Data
@TableName("user_evaluation")
public class UserEvaluation {

    @TableId(type = IdType.INPUT)
    private String id;

    private String taskId;

    private String taskTitle;

    private String reviewerId;

    private String reviewer;

    private String revieweeId;

    private String reviewee;

    private Integer rating;

    private String content;

    /** 展示时间，如 12-20 13:20 */
    private String date;

    /** 管理端是否已核验：0 未核验，1 已核验 */
    private Integer verified;

    private LocalDateTime createTime;
}
