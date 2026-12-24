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

    /**
     * 沟通语言筛选：关键词或逗号分隔的多个关键词（包含任一的宽松匹配）。
     * 注意参数名不能叫 lang —— 请求层统一用 lang 传界面语言（zh-CN / en-US）。
     */
    private String langTag;

    private Integer page = 1;

    private Integer pageSize = 50;
}
