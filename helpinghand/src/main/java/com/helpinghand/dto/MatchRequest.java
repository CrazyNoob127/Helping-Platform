package com.helpinghand.dto;

import lombok.Data;

import java.util.List;

/**
 * 智能匹配请求。
 */
@Data
public class MatchRequest {

    private String taskId;

    /** 模拟搜索范围（公里），默认 3 */
    private Double maxDistance = 3.0;

    /**
     * 本次匹配的沟通语言条件（用户自由填写，最多 5 个）。
     * 留空时回退到任务自身的语言要求；仍为空则不限语言。
     */
    private List<String> langTags;
}
