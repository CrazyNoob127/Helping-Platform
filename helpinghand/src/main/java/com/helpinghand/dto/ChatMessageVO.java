package com.helpinghand.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 会话中的单条消息，字段与前端 ChatMessage 一致。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageVO {

    private String id;

    /** me / other */
    private String from;

    private String text;

    private String time;
}
