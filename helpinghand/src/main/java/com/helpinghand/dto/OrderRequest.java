package com.helpinghand.dto;

import lombok.Data;

/**
 * 接单 / 开始任务请求。helperId 为空时使用当前登录用户。
 */
@Data
public class OrderRequest {

    private String taskId;

    private String helperId;
}
