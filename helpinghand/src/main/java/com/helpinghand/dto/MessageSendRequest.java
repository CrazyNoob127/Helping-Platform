package com.helpinghand.dto;

import lombok.Data;

/**
 * 发送消息请求。
 */
@Data
public class MessageSendRequest {

    private String conversationId;

    private String content;
}
