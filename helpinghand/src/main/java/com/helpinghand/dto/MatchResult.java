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
}
