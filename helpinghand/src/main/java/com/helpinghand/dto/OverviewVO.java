package com.helpinghand.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 登录页 / 首页使用的公开概览数据，全部来自数据库实时统计。
 */
@Data
public class OverviewVO {

    /** 与驾驶舱 summary 一致：用户数、任务数、进行中、已完成、完成率等 */
    private Map<String, Object> summary;

    /** 平台平均响应时间（分钟），由用户响应时间求平均 */
    private Integer avgResponseMinutes;

    /** 当前招募中任务里最近的模拟距离（km） */
    private Double nearestDistanceKm;

    /** 最新互助动态：最近完成的评价 */
    private List<Map<String, Object>> activities;

    /** 平台公告：最新系统消息 */
    private List<Map<String, Object>> announcements;
}
