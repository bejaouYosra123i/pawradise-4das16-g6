package com.pawradise.vetcare.dto;

import java.math.BigDecimal;

public record CampaignDto(String title, BigDecimal goalAmount, BigDecimal currentAmount,
                          String currency, String status) {}
