package com.helpinghand.dto;

import lombok.Data;

/**
 * 悬赏大厅查询条件，与前端 TaskQuery 对应。
 */
@Data
public class TaskQuery {

    private String keyword;

    private String category;

    private String community;

    private String urgency;

    private String status;

    private String publisherId;

    private Integer page = 1;

    private Integer pageSize = 50;
}
