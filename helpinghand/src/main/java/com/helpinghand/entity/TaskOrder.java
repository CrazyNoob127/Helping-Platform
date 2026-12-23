package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 任务订单，字段与前端 AdminOrder 对应。
 */
@Data
@TableName("task_order")
@Schema(description = "任务订单")
public class TaskOrder {

    @TableId(type = IdType.INPUT)
    private String id;

    private String taskId;

    private String taskTitle;

    private String clientId;

    private String client;

    private String helperId;

    private String helper;

    private BigDecimal amount;

    /** 待处理 / 进行中 / 已完成 / 已取消 */
    private String status;

    private String createdAt;

    private String finishedAt;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
