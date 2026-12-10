package com.pawradise.lostandfoundservice.dto;

import com.pawradise.lostandfoundservice.enums.HandoverDecision;

import java.util.List;

public record HandoverResult(
        Long reportId,
        HandoverDecision decision,
        List<String> conditions,
        List<String> blockers
) {}
