package com.helpinghand.dto;

import lombok.Data;

import java.util.List;

/**
 * 匹配推荐结果，字段与前端 Helper + score/reasons 对齐。
 */
@Data
public class MatchCandidate {

    private String id;

    private String name;

    private String avatar;

    /** 擅长分类，UserCard 会展示 */
    private String category;

    private List<String> skills;

    private String distance;

    private Double distanceKm;

    private Double rating;

    private Integer helpedCount;

    private String responseTime;

    private String intro;

    /** 综合匹配分 0-100 */
    private Integer score;

    /** 技能匹配得分 */
    private Integer skillScore;

    /** 信用评分（按评价换算） */
    private Integer creditScore;

    /** 距离得分，前端杂项展示 */
    private Integer distanceScore;

    /** 推荐理由 */
    private List<String> reasons;

    /** 候选伙伴登记的沟通语言标签（用户原文） */
    private List<String> langTags;

    /** 是否命中本次语言条件 */
    private Boolean langMatched;

    /** 语言匹配说明（按请求语言返回） */
    private String langMatchNote;
}
