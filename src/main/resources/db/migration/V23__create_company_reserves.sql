-- Reservas da empresa (decisão 36): dinheiro separado para um fim (aquisição de equipamento, férias,
-- 13º), no molde das metas pessoais. O dinheiro continua no caixa: o saldo não muda, o disponível
-- desconta o reservado. Aporte e resgate são movimentos com data; o saldo da reserva é a soma deles.
CREATE TABLE company_reserves (
    id             BIGSERIAL     PRIMARY KEY,
    user_id        BIGINT        NOT NULL,
    company_id     BIGINT        NOT NULL,
    name           VARCHAR(80)   NOT NULL,
    target_amount  NUMERIC(19,2) NOT NULL,
    deadline       DATE,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_company_reserves_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_company_reserves_company FOREIGN KEY (company_id) REFERENCES companies (id),
    CONSTRAINT ck_company_reserves_target CHECK (target_amount > 0)
);

CREATE INDEX idx_company_reserves_user_id ON company_reserves (user_id);
CREATE INDEX idx_company_reserves_company_id ON company_reserves (company_id);

CREATE TABLE company_reserve_movements (
    id          BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    reserve_id  BIGINT        NOT NULL,
    kind        VARCHAR(20)   NOT NULL,
    amount      NUMERIC(19,2) NOT NULL,
    date        DATE          NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_company_reserve_movements_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_company_reserve_movements_reserve FOREIGN KEY (reserve_id) REFERENCES company_reserves (id),
    CONSTRAINT ck_company_reserve_movements_kind CHECK (kind IN ('DEPOSIT', 'WITHDRAWAL')),
    CONSTRAINT ck_company_reserve_movements_amount CHECK (amount > 0)
);

CREATE INDEX idx_company_reserve_movements_user_id ON company_reserve_movements (user_id);
CREATE INDEX idx_company_reserve_movements_reserve_id ON company_reserve_movements (reserve_id);
