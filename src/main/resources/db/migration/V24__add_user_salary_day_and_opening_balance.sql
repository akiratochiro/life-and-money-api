-- O dia do salário e o saldo inicial da pessoa (decisão 37). O saldo atual das finanças pessoais
-- nasce do saldo inicial, do começo do dia informado; o dia do salário fecha o ciclo das contas que
-- entram no disponível. Os três são opcionais, e o saldo vem sempre com a data.
ALTER TABLE users
    ADD COLUMN salary_day           INTEGER,
    ADD COLUMN opening_balance      NUMERIC(19,2),
    ADD COLUMN opening_balance_date DATE,
    ADD CONSTRAINT ck_users_salary_day CHECK (salary_day BETWEEN 1 AND 31),
    ADD CONSTRAINT ck_users_opening_balance CHECK ((opening_balance IS NULL) = (opening_balance_date IS NULL));
