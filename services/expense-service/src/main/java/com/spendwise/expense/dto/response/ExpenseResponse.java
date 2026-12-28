package com.spendwise.expense.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ExpenseResponse(

        UUID id,

        String title,

        String description,

        BigDecimal amount,

        String category,

        LocalDate expenseDate,

        Instant createdAt,

        Instant updatedAt

) {
}
