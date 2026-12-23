package com.helpinghand.dto;

import lombok.Data;

/**
 * 提交评价请求。
 */
@Data
public class EvaluationRequest {

    private String taskId;

    private String taskTitle;

    private String reviewerId;

    private String revieweeId;

    private Integer rating;

    private String content;
}
