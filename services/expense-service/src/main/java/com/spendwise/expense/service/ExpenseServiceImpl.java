package com.spendwise.expense.service;

import com.spendwise.expense.dto.request.CreateExpenseRequest;
import com.spendwise.expense.dto.request.UpdateExpenseRequest;
import com.spendwise.expense.dto.response.ExpenseResponse;
import com.spendwise.expense.entity.Expense;
import com.spendwise.expense.exception.ExpenseNotFoundException;
import com.spendwise.expense.mapper.ExpenseMapper;
import com.spendwise.expense.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseMapper expenseMapper;

    @Override
    public ExpenseResponse createExpense(
            CreateExpenseRequest request,
            UUID userId
    ) {
        Expense expense = expenseMapper.toEntity(request, userId);

        Expense savedExpense = expenseRepository.save(expense);

        return expenseMapper.toResponse(savedExpense);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExpenseResponse> getAllExpenses(UUID userId) {
        return expenseRepository
                .findAllByUserIdOrderByExpenseDateDesc(userId)
                .stream()
                .map(expenseMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseResponse getExpenseById(
            UUID expenseId,
            UUID userId
    ) {
        Expense expense = findExpenseByIdAndUserId(expenseId, userId);

        return expenseMapper.toResponse(expense);
    }

    @Override
    public ExpenseResponse updateExpense(
            UUID expenseId,
            UpdateExpenseRequest request,
            UUID userId
    ) {
        Expense expense = findExpenseByIdAndUserId(expenseId, userId);

        expense.setTitle(request.title().trim());
        expense.setDescription(request.description());
        expense.setAmount(request.amount());
        expense.setCategory(request.category().trim().toUpperCase(Locale.ROOT));
        expense.setExpenseDate(request.expenseDate());

        return expenseMapper.toResponse(expense);
    }

    @Override
    public void deleteExpense(
            UUID expenseId,
            UUID userId
    ) {
        Expense expense = findExpenseByIdAndUserId(expenseId, userId);

        expenseRepository.delete(expense);
    }

    private Expense findExpenseByIdAndUserId(
            UUID expenseId,
            UUID userId
    ) {
        return expenseRepository
                .findByIdAndUserId(expenseId, userId)
                .orElseThrow(() ->
                        new ExpenseNotFoundException("Expense not found")
                );
    }
}