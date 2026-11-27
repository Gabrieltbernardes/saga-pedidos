CREATE TABLE pagamentos (
    id             UUID PRIMARY KEY,
    pedido_id      UUID           NOT NULL UNIQUE,
    cliente        VARCHAR(120),
    valor          NUMERIC(12, 2) NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    motivo_recusa  VARCHAR(30),
    processado_em  TIMESTAMPTZ    NOT NULL,
    versao         BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT ck_pagamentos_status CHECK (status IN ('APROVADO', 'RECUSADO')),
    CONSTRAINT ck_pagamentos_motivo CHECK ((status = 'RECUSADO') = (motivo_recusa IS NOT NULL))
);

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
