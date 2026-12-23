package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 智能匹配记录。
 */
@Data
@TableName("match_record")
public class MatchRecord {

    @TableId(type = IdType.INPUT)
    private String id;

    private String taskId;

    private String taskTitle;

    private String category;

    private Integer candidates;

    private Integer bestScore;

    /** 已匹配 / 匹配中 / 已关闭 */
    private String result;

    private String createdAt;

    private LocalDateTime createTime;

    @TableField(exist = false)
    private List<MatchRecordItem> recommended;
}
