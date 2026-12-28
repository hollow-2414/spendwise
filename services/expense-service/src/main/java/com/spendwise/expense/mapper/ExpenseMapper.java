package com.spendwise.expense.mapper;

import com.spendwise.expense.dto.request.CreateExpenseRequest;
import com.spendwise.expense.dto.response.ExpenseResponse;
import com.spendwise.expense.entity.Expense;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

@Component
public class ExpenseMapper {

    public Expense toEntity(CreateExpenseRequest request, UUID userId) {
        Expense expense = new Expense();

        expense.setId(UUID.randomUUID());
        expense.setUserId(userId);
        expense.setTitle(request.title().trim());
        expense.setDescription(request.description());
        expense.setAmount(request.amount());
        expense.setCategory(
                request.category().trim().toUpperCase(Locale.ROOT)
        );
        expense.setExpenseDate(request.expenseDate());

        return expense;
    }

    public ExpenseResponse toResponse(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getTitle(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getCategory(),
                expense.getExpenseDate(),
                expense.getCreatedAt(),
                expense.getUpdatedAt()
        );
    }
}