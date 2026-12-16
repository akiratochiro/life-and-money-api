-- Cartões de crédito, compras parceladas, pagamentos de fatura e a forma de pagamento da transação
-- (decisão 38). Cada parcela é uma transação, no mês dela; a fatura de cada parcela sai do dia de
-- fechamento do cartão, na leitura. A compra no crédito só sai do saldo quando a fatura é paga.
CREATE TABLE cards (
    id            BIGSERIAL     PRIMARY KEY,
    user_id       BIGINT        NOT NULL,
    nickname      VARCHAR(40),
    last_digits   VARCHAR(4)    NOT NULL,
    kind          VARCHAR(10)   NOT NULL,
    closing_day   INTEGER       NOT NULL,
    due_day       INTEGER       NOT NULL,
    credit_limit  NUMERIC(19,2) NOT NULL,
    archived      BOOLEAN       NOT NULL DEFAULT false,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_cards_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_cards_last_digits CHECK (last_digits ~ '^[0-9]{4}$'),
    CONSTRAINT ck_cards_kind CHECK (kind IN ('PHYSICAL', 'VIRTUAL')),
    CONSTRAINT ck_cards_closing_day CHECK (closing_day BETWEEN 1 AND 31),
    CONSTRAINT ck_cards_due_day CHECK (due_day BETWEEN 1 AND 31),
    CONSTRAINT ck_cards_limit CHECK (credit_limit > 0)
);

CREATE INDEX idx_cards_user_id ON cards (user_id);

CREATE TABLE card_purchases (
    id                 BIGSERIAL     PRIMARY KEY,
    user_id            BIGINT        NOT NULL,
    card_id            BIGINT        NOT NULL,
    total_amount       NUMERIC(19,2) NOT NULL,
    installment_count  INTEGER       NOT NULL,
    purchase_date      DATE          NOT NULL,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_card_purchases_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_card_purchases_card FOREIGN KEY (card_id) REFERENCES cards (id),
    CONSTRAINT ck_card_purchases_total CHECK (total_amount > 0),
    CONSTRAINT ck_card_purchases_installments CHECK (installment_count BETWEEN 1 AND 24)
);

CREATE INDEX idx_card_purchases_user_id ON card_purchases (user_id);
CREATE INDEX idx_card_purchases_card_id ON card_purchases (card_id);

CREATE TABLE card_invoice_payments (
    id             BIGSERIAL     PRIMARY KEY,
    user_id        BIGINT        NOT NULL,
    card_id        BIGINT        NOT NULL,
    invoice_month  DATE          NOT NULL,
    amount         NUMERIC(19,2) NOT NULL,
    paid_on        DATE          NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_card_invoice_payments_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_card_invoice_payments_card FOREIGN KEY (card_id) REFERENCES cards (id),
    CONSTRAINT ck_card_invoice_payments_month CHECK (EXTRACT(DAY FROM invoice_month) = 1),
    CONSTRAINT ck_card_invoice_payments_amount CHECK (amount > 0)
);

CREATE INDEX idx_card_invoice_payments_user_id ON card_invoice_payments (user_id);
CREATE INDEX idx_card_invoice_payments_card_id ON card_invoice_payments (card_id);

-- As transações que já existem são de conta (Pix, dinheiro, transferência).
ALTER TABLE transactions
    ADD COLUMN payment_method     VARCHAR(10) NOT NULL DEFAULT 'ACCOUNT',
    ADD COLUMN card_id            BIGINT,
    ADD COLUMN card_purchase_id   BIGINT,
    ADD COLUMN installment_number INTEGER,
    ADD COLUMN installment_count  INTEGER,
    ADD CONSTRAINT ck_transactions_payment_method CHECK (payment_method IN ('ACCOUNT', 'DEBIT', 'CREDIT')),
    ADD CONSTRAINT fk_transactions_card FOREIGN KEY (card_id) REFERENCES cards (id),
    ADD CONSTRAINT fk_transactions_card_purchase FOREIGN KEY (card_purchase_id) REFERENCES card_purchases (id),
    ADD CONSTRAINT ck_transactions_credit CHECK (
        (payment_method = 'CREDIT') = (card_purchase_id IS NOT NULL)
        AND (card_purchase_id IS NULL) = (card_id IS NULL)
        AND (card_purchase_id IS NULL) = (installment_number IS NULL)
        AND (card_purchase_id IS NULL) = (installment_count IS NULL));

CREATE INDEX idx_transactions_card_id ON transactions (card_id);
CREATE INDEX idx_transactions_card_purchase_id ON transactions (card_purchase_id);
