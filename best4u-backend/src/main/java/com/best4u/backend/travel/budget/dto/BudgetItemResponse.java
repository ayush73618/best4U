package com.best4u.backend.travel.budget.dto;

import java.math.BigDecimal;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class BudgetItemResponse {
    Long id;
    String category;
    String description;
    BigDecimal amount;
}
