package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "无障碍免登录发布结果（含匿名查询凭证）")
public class AccessiblePublishResponse {

    @Schema(description = "任务编号")
    private String taskId;

    @Schema(description = "任务标题")
    private String title;

    @Schema(description = "当前状态")
    private String status;

    @Schema(description = "匿名查询凭证，仅在发布时返回一次")
    private String credential;

    @Schema(description = "建议的轮询间隔（毫秒）")
    private long pollIntervalMs;

    @Schema(description = "提示信息（不落库的联系方式不会公开展示）")
    private String notice;
}