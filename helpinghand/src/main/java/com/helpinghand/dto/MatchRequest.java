package com.helpinghand.dto;

import lombok.Data;

/**
 * 智能匹配请求。
 */
@Data
public class MatchRequest {

    private String taskId;

    /** 模拟搜索范围（公里），默认 3 */
    private Double maxDistance = 3.0;
}
