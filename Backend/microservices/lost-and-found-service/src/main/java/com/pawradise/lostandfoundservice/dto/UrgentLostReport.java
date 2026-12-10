package com.pawradise.lostandfoundservice.dto;

import com.pawradise.lostandfoundservice.entity.LostReport;

public record UrgentLostReport(
        LostReport report,
        long hoursLeft,
        boolean overdue
) {}
