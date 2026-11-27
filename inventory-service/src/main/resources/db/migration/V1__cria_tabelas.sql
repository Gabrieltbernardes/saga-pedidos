CREATE TABLE produtos (
    sku                    VARCHAR(50) PRIMARY KEY,
    nome                   VARCHAR(120) NOT NULL,
    quantidade_disponivel  INTEGER      NOT NULL,
    -- A regra do domínio garante isso; o banco garante de novo
    CONSTRAINT ck_produtos_sem_estoque_negativo CHECK (quantidade_disponivel >= 0)
);

CREATE TABLE reservas (
    id             UUID PRIMARY KEY,
    pedido_id      UUID        NOT NULL UNIQUE,
    status         VARCHAR(20) NOT NULL,
    criada_em      TIMESTAMPTZ NOT NULL,
    atualizada_em  TIMESTAMPTZ NOT NULL,
    versao         BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT ck_reservas_status CHECK (status IN ('RESERVADA', 'LIBERADA'))
);

CREATE TABLE reserva_itens (
    reserva_id  UUID        NOT NULL REFERENCES reservas (id),
    sku         VARCHAR(50) NOT NULL REFERENCES produtos (sku),
    quantidade  INTEGER     NOT NULL CHECK (quantidade > 0)
);

CREATE INDEX ix_reserva_itens_reserva ON reserva_itens (reserva_id);

CREATE TABLE outbox (
    id              UUID PRIMARY KEY,
    aggregate_id    UUID         NOT NULL,
    topic           VARCHAR(100) NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    correlation_id  VARCHAR(100),
    payload         JSONB        NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at    TIMESTAMPTZ
);

CREATE INDEX ix_outbox_pendentes ON outbox (created_at) WHERE published_at IS NULL;

CREATE TABLE processed_events (
    event_id      UUID PRIMARY KEY,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
