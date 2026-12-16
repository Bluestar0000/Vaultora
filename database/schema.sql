CREATE TABLE customers (
    customer_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(254) NOT NULL UNIQUE,
    phone       VARCHAR(20)  NOT NULL UNIQUE,
    address     VARCHAR(255),
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                CHECK (status IN ('ACTIVE','INACTIVE')),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE accounts (
    account_id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id          BIGINT NOT NULL,
    account_number       VARCHAR(20) NOT NULL UNIQUE,
    account_type         VARCHAR(20) NOT NULL
                         CHECK (account_type IN ('SAVINGS','CURRENT')),
    balance              NUMERIC(19,2) NOT NULL DEFAULT 0.00
                         CHECK (balance >= 0),
    currency             CHAR(3) NOT NULL DEFAULT 'INR',
    annual_interest_rate NUMERIC(5,2) NOT NULL DEFAULT 0.00
                         CHECK (annual_interest_rate >= 0 AND annual_interest_rate <= 20),
    status               VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                         CHECK (status IN ('ACTIVE','FROZEN','CLOSED')),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_account_customer
        FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
);

CREATE TABLE transactions (
    transaction_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reference_number   UUID NOT NULL,
    account_id         BIGINT NOT NULL,
    transaction_type   VARCHAR(20) NOT NULL
                       CHECK (transaction_type IN ('DEPOSIT','WITHDRAWAL','TRANSFER','INTEREST')),
    direction          VARCHAR(10) NOT NULL
                       CHECK (direction IN ('DEBIT','CREDIT')),
    amount             NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    related_account_id BIGINT,
    description        VARCHAR(255),
    status             VARCHAR(20) NOT NULL DEFAULT 'SUCCESS'
                       CHECK (status IN ('SUCCESS','FAILED')),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_transaction_account
        FOREIGN KEY (account_id) REFERENCES accounts(account_id),
    CONSTRAINT fk_related_account
        FOREIGN KEY (related_account_id) REFERENCES accounts(account_id),
    CONSTRAINT uq_reference_account
        UNIQUE (reference_number, account_id),
    CONSTRAINT chk_not_same_account
        CHECK (related_account_id IS NULL OR related_account_id <> account_id),
    CONSTRAINT chk_transfer_has_related
        CHECK ((transaction_type = 'TRANSFER' AND related_account_id IS NOT NULL)
            OR (transaction_type <> 'TRANSFER' AND related_account_id IS NULL)),
    CONSTRAINT chk_type_direction
        CHECK ((transaction_type IN ('DEPOSIT','INTEREST') AND direction = 'CREDIT')
            OR (transaction_type = 'WITHDRAWAL' AND direction = 'DEBIT')
            OR  transaction_type = 'TRANSFER')
);

CREATE INDEX idx_transactions_account_created
    ON transactions (account_id, created_at DESC);
CREATE INDEX idx_accounts_customer
    ON accounts (customer_id);

CREATE TABLE interest_postings (
    account_id   BIGINT NOT NULL,
    period_month DATE NOT NULL,
    amount       NUMERIC(19,2) NOT NULL CHECK (amount >= 0),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (account_id, period_month),
    CONSTRAINT fk_interest_account
        FOREIGN KEY (account_id) REFERENCES accounts(account_id)
);

CREATE TABLE idempotency_keys (
    owner           VARCHAR(254)  NOT NULL,
    idem_key        VARCHAR(64)   NOT NULL,
    request_hash    VARCHAR(64)   NOT NULL,
    resp_account_id BIGINT,
    resp_balance    NUMERIC(19,2),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT idempotency_keys_pkey PRIMARY KEY (owner, idem_key)
);

CREATE INDEX idx_idempotency_created ON idempotency_keys (created_at);

CREATE TABLE app_users (
    user_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('CUSTOMER', 'ADMIN')),
    customer_id   BIGINT UNIQUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_user_customer FOREIGN KEY (customer_id) REFERENCES customers (customer_id),
    CONSTRAINT chk_role_customer CHECK (
        (role = 'CUSTOMER' AND customer_id IS NOT NULL)
        OR (role = 'ADMIN' AND customer_id IS NULL)
    )
);