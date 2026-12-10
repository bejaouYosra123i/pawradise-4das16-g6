package com.pawradise.lostandfoundservice.dto;

import com.pawradise.lostandfoundservice.enums.VerificationDecision;

import java.util.List;

public record ClaimVerificationResult(
        Long claimId,
        Long reportId,
        double score,
        VerificationDecision decision,
        List<String> details
) {}
