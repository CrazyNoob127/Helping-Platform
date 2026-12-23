package com.helpinghand.dto;

import lombok.Data;

import java.util.List;

/**
 * 消息会话，字段与前端 Conversation 一致。
 */
@Data
public class ConversationVO {

    private String id;

    private String name;

    private String avatar;

    /** task / system */
    private String type;

    private String taskTitle;

    private Integer unread;

    private String updatedAt;

    private List<ChatMessageVO> messages;
}
