package com.helpinghand.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 管理端数据驾驶舱返回结构，与前端 DashboardData 对齐。
 */
@Data
public class DashboardVO {

    private List<Map<String, Object>> stats;

    private Map<String, Object> trend;

    private List<Map<String, Object>> categoryStats;

    private Map<String, Object> completionStats;

    private List<Map<String, Object>> latestTasks;

    private List<Map<String, Object>> orderStats;

    private Map<String, Object> amount;

    /**
     * 首页/驾驶舱通用概览：用户数、任务数、进行中、已完成、完成率等。
     * 首页英雄区直接展示，避免前端出现写死的演示数字。
     */
    private Map<String, Object> summary;
}
