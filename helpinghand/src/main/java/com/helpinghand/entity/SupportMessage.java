package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台客服会话消息（固定客服，不可删除单条，仅支持整会话清空）。
 */
@Data
@TableName("cs_support_message")
public class SupportMessage {

    @TableId(type = IdType.INPUT)
    private String id;

    private String userId;

    /** user / support */
    private String role;

    /** 完整文本：用户侧为 ``文字（语种）``，客服侧为模型原文 */
    private String content;

    /** 用户正文（去掉语种后缀） */
    private String text;

    private String languageCode;

    private String languageName;

    private LocalDateTime createTime;
}