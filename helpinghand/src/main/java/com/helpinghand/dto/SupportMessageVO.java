package com.helpinghand.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "平台客服消息")
public class SupportMessageVO {

    private String id;

    /** user / support */
    private String role;

    /** 完整文本：用户侧为 ``文字（语种）``，客服侧为模型原文 */
    private String content;

    /** 用户侧去掉语种后缀的正文 */
    private String text;

    private String languageCode;

    private String languageName;

    private String createdAt;
}