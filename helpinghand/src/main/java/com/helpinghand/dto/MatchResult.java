package com.helpinghand.dto;

import lombok.Data;

import java.util.List;

@Data
public class MatchResult {

    private String recordId;

    private String taskId;

    private String taskTitle;

    private Double maxDistance;

    private Integer bestScore;

    private Integer averageScore;

    private List<MatchCandidate> candidates;

    /** 本次匹配实际使用的沟通语言条件（请求值优先，其次任务要求；空数组表示不限） */
    private List<String> langTags;

    /** 语言条件的匹配说明（按请求语言返回） */
    private String langMatchNote;

    /** 命中语言条件的候选人数 */
    private Integer langMatchedCount;
}
