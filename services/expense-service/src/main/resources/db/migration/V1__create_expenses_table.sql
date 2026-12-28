CREATE TABLE expenses (
                          id UUID PRIMARY KEY,

                          user_id UUID NOT NULL,

                          title VARCHAR(150) NOT NULL,

                          description VARCHAR(1000),

                          amount NUMERIC(12, 2) NOT NULL,

                          category VARCHAR(50) NOT NULL,

                          expense_date DATE NOT NULL,

                          created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                          updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                          CONSTRAINT chk_expense_amount_positive
                              CHECK (amount > 0)
);

CREATE INDEX idx_expenses_user_id
    ON expenses (user_id);

CREATE INDEX idx_expenses_user_date
    ON expenses (user_id, expense_date);