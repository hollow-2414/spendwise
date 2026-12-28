package com.spendwise.expense.service;

import com.spendwise.expense.dto.request.CreateExpenseRequest;
import com.spendwise.expense.dto.request.UpdateExpenseRequest;
import com.spendwise.expense.dto.response.ExpenseResponse;

import java.util.List;
import java.util.UUID;

public interface ExpenseService {

    ExpenseResponse createExpense(
            CreateExpenseRequest request,
            UUID userId
    );

    List<ExpenseResponse> getAllExpenses(UUID userId);

    ExpenseResponse getExpenseById(
            UUID expenseId,
            UUID userId
    );

    ExpenseResponse updateExpense(
            UUID expenseId,
            UpdateExpenseRequest request,
            UUID userId
    );

    void deleteExpense(
            UUID expenseId,
            UUID userId
    );
}
