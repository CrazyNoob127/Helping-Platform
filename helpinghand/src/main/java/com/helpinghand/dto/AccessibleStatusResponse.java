package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "无障碍悬赏状态（凭匿名凭证查询）")
public class AccessibleStatusResponse {

    @Schema(description = "任务编号")
    private String taskId;

    @Schema(description = "任务标题")
    private String title;

    @Schema(description = "当前状态：招募中 / 进行中 / 待处理 / 已完成 / 已取消 / 已关闭")
    private String status;

    @Schema(description = "是否已被接取")
    private boolean accepted;

    @Schema(description = "帮助者昵称（未接取为空串）")
    private String helperName;

    @Schema(description = "接取时间文本（未接取为空串）")
    private String acceptedAt;

    @Schema(description = "紧急程度")
    private String urgency;

    @Schema(description = "联系方式（仅凭证持有人可见，未填写为空串）")
    private String contact;

    @Schema(description = "建议轮询间隔（毫秒）")
    private long pollIntervalMs;
}