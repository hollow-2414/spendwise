
package com.spendwise.expense.mapper;

import com.spendwise.expense.dto.request.CreateExpenseRequest;
import com.spendwise.expense.dto.response.ExpenseResponse;
import com.spendwise.expense.entity.Expense;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseMapperTest {

    private ExpenseMapper expenseMapper;

    @BeforeEach
    void setUp() {
        expenseMapper = new ExpenseMapper();
    }

    @Test
    void toEntityShouldMapRequestAndUserIdCorrectly() {
        UUID userId = UUID.randomUUID();

        CreateExpenseRequest request = new CreateExpenseRequest(
                "  Coffee  ",
                "Morning coffee",
                new BigDecimal("4.50"),
                "food",
                LocalDate.now()
        );

        Expense expense = expenseMapper.toEntity(request, userId);

        assertNotNull(expense.getId());
        assertEquals(userId, expense.getUserId());
        assertEquals("Coffee", expense.getTitle());
        assertEquals("Morning coffee", expense.getDescription());
        assertEquals(new BigDecimal("4.50"), expense.getAmount());
        assertEquals("FOOD", expense.getCategory());
        assertEquals(LocalDate.now(), expense.getExpenseDate());
    }

    @Test
    void toResponseShouldMapExpenseWithoutExposingUserId() {
        UUID expenseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Expense expense = new Expense();
        expense.setId(expenseId);
        expense.setUserId(userId);
        expense.setTitle("Coffee");
        expense.setDescription("Morning coffee");
        expense.setAmount(new BigDecimal("4.50"));
        expense.setCategory("FOOD");
        expense.setExpenseDate(LocalDate.now());
        expense.setCreatedAt(Instant.now());
        expense.setUpdatedAt(Instant.now());

        ExpenseResponse response = expenseMapper.toResponse(expense);

        assertEquals(expenseId, response.id());
        assertEquals("Coffee", response.title());
        assertEquals("Morning coffee", response.description());
        assertEquals(new BigDecimal("4.50"), response.amount());
        assertEquals("FOOD", response.category());
        assertEquals(expense.getExpenseDate(), response.expenseDate());
        assertEquals(expense.getCreatedAt(), response.createdAt());
        assertEquals(expense.getUpdatedAt(), response.updatedAt());
    }
}
