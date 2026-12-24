package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 无障碍免登录发布悬赏请求（视障人士专用入口）。
 * 只保留发布悬赏必需字段，不携带用户身份信息。
 */
@Data
@Schema(description = "无障碍免登录发布悬赏请求")
public class AccessiblePublishRequest {

    @Schema(description = "悬赏标题（2–40 字）", example = "请帮我到社区驿站取一个快递")
    private String title;

    @Schema(description = "任务描述（5–500 字，可用语音输入）", example = "包裹不大，取件码接单后发送，放到 3 号楼门口即可。")
    private String description;

    @Schema(description = "任务地点", example = "阳光社区 3 号楼")
    private String location;

    @Schema(description = "紧急程度：普通 / 紧急", example = "普通")
    private String urgency;

    @Schema(description = "沟通语言（可自填，最多 5 个）", example = "[\"中文\"]")
    private List<String> langTags;

    @Schema(description = "联系方式（选填，仅凭证持有人可查询）", example = "138****0000")
    private String contact;
}