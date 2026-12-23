package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统消息（按会话分组存储），字段覆盖前端 Conversation / ChatMessage。
 */
@Data
@TableName("sys_message")
public class SysMessage {

    @TableId(type = IdType.INPUT)
    private String id;

    private String conversationId;

    /** 所属用户（当前登录人） */
    private String userId;

    /** 会话对方名称 */
    private String name;

    private String avatar;

    /** task / system */
    private String type;

    private String taskTitle;

    private String content;

    /** in=对方发来，out=我发出 */
    private String direction;

    private Integer isRead;

    private String timeLabel;

    private LocalDateTime createTime;

    private Integer sortNo;
}
