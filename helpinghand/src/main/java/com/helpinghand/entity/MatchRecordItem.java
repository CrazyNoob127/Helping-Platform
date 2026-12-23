package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 匹配候选明细。
 */
@Data
@TableName("match_record_item")
public class MatchRecordItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String recordId;

    private String userId;

    private String name;

    private String avatar;

    private Integer score;

    private String distance;

    private BigDecimal distanceKm;

    private Integer skillScore;

    private Integer creditScore;

    private String reasons;

    private Integer sortNo;
}
