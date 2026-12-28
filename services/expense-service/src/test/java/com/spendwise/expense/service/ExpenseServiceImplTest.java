
package com.spendwise.expense.service;

import com.spendwise.expense.dto.request.CreateExpenseRequest;
import com.spendwise.expense.dto.request.UpdateExpenseRequest;
import com.spendwise.expense.dto.response.ExpenseResponse;
import com.spendwise.expense.entity.Expense;
import com.spendwise.expense.exception.ExpenseNotFoundException;
import com.spendwise.expense.mapper.ExpenseMapper;
import com.spendwise.expense.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceImplTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private ExpenseMapper expenseMapper;

    @InjectMocks
    private ExpenseServiceImpl expenseService;

    private UUID userId;
    private UUID expenseId;
    private Expense expense;
    private ExpenseResponse expenseResponse;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        expenseId = UUID.randomUUID();

        expense = new Expense();
        expense.setId(expenseId);
        expense.setUserId(userId);
        expense.setTitle("Coffee");
        expense.setDescription("Morning coffee");
        expense.setAmount(new BigDecimal("4.50"));
        expense.setCategory("FOOD");
        expense.setExpenseDate(LocalDate.now());
        expense.setCreatedAt(Instant.now());
        expense.setUpdatedAt(Instant.now());

        expenseResponse = new ExpenseResponse(
                expenseId,
                expense.getTitle(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getCategory(),
                expense.getExpenseDate(),
                expense.getCreatedAt(),
                expense.getUpdatedAt()
        );
    }

    @Test
    void createExpenseShouldSaveExpenseForUser() {
        CreateExpenseRequest request = new CreateExpenseRequest(
                "Coffee",
                "Morning coffee",
                new BigDecimal("4.50"),
                "food",
                LocalDate.now()
        );

        when(expenseMapper.toEntity(request, userId))
                .thenReturn(expense);

        when(expenseRepository.save(expense))
                .thenReturn(expense);

        when(expenseMapper.toResponse(expense))
                .thenReturn(expenseResponse);

        ExpenseResponse result =
                expenseService.createExpense(request, userId);

        assertEquals(expenseResponse, result);

        verify(expenseMapper).toEntity(request, userId);
        verify(expenseRepository).save(expense);
        verify(expenseMapper).toResponse(expense);
    }

    @Test
    void getAllExpensesShouldReturnUsersExpenses() {
        when(expenseRepository
                .findAllByUserIdOrderByExpenseDateDesc(userId))
                .thenReturn(List.of(expense));

        when(expenseMapper.toResponse(expense))
                .thenReturn(expenseResponse);

        List<ExpenseResponse> result =
                expenseService.getAllExpenses(userId);

        assertEquals(1, result.size());
        assertEquals(expenseResponse, result.getFirst());

        verify(expenseRepository)
                .findAllByUserIdOrderByExpenseDateDesc(userId);

        verify(expenseMapper).toResponse(expense);
    }

    @Test
    void getAllExpensesShouldReturnEmptyListWhenNoExpensesExist() {
        when(expenseRepository
                .findAllByUserIdOrderByExpenseDateDesc(userId))
                .thenReturn(List.of());

        List<ExpenseResponse> result =
                expenseService.getAllExpenses(userId);

        assertTrue(result.isEmpty());

        verify(expenseRepository)
                .findAllByUserIdOrderByExpenseDateDesc(userId);

        verifyNoInteractions(expenseMapper);
    }

    @Test
    void getExpenseByIdShouldReturnUsersExpense() {
        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.of(expense));

        when(expenseMapper.toResponse(expense))
                .thenReturn(expenseResponse);

        ExpenseResponse result =
                expenseService.getExpenseById(expenseId, userId);

        assertEquals(expenseResponse, result);

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verify(expenseMapper).toResponse(expense);
    }

    @Test
    void getExpenseByIdShouldThrowWhenExpenseDoesNotBelongToUser() {
        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                ExpenseNotFoundException.class,
                () -> expenseService.getExpenseById(expenseId, userId)
        );

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verifyNoInteractions(expenseMapper);
    }

    @Test
    void updateExpenseShouldUpdateExistingExpense() {
        UpdateExpenseRequest request = new UpdateExpenseRequest(
                "Lunch",
                "Office lunch",
                new BigDecimal("12.50"),
                "food",
                LocalDate.now()
        );

        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.of(expense));

        when(expenseMapper.toResponse(expense))
                .thenReturn(expenseResponse);

        ExpenseResponse result =
                expenseService.updateExpense(expenseId, request, userId);

        assertEquals(expenseResponse, result);

        assertEquals("Lunch", expense.getTitle());
        assertEquals("Office lunch", expense.getDescription());
        assertEquals(new BigDecimal("12.50"), expense.getAmount());
        assertEquals("FOOD", expense.getCategory());
        assertEquals(LocalDate.now(), expense.getExpenseDate());

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verify(expenseMapper).toResponse(expense);

        verify(expenseRepository, never()).save(any());
    }

    @Test
    void updateExpenseShouldThrowWhenExpenseDoesNotBelongToUser() {
        UpdateExpenseRequest request = new UpdateExpenseRequest(
                "Lunch",
                "Office lunch",
                new BigDecimal("12.50"),
                "food",
                LocalDate.now()
        );

        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                ExpenseNotFoundException.class,
                () -> expenseService.updateExpense(
                        expenseId,
                        request,
                        userId
                )
        );

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verifyNoInteractions(expenseMapper);
    }

    @Test
    void deleteExpenseShouldDeleteUsersExpense() {
        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.of(expense));

        expenseService.deleteExpense(expenseId, userId);

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verify(expenseRepository).delete(expense);
    }

    @Test
    void deleteExpenseShouldThrowWhenExpenseDoesNotBelongToUser() {
        when(expenseRepository.findByIdAndUserId(expenseId, userId))
                .thenReturn(Optional.empty());

        assertThrows(
                ExpenseNotFoundException.class,
                () -> expenseService.deleteExpense(expenseId, userId)
        );

        verify(expenseRepository)
                .findByIdAndUserId(expenseId, userId);

        verify(expenseRepository, never()).delete(any());
    }
}

