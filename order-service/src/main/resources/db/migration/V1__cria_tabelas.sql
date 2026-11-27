CREATE TABLE pedidos (
    id                   UUID PRIMARY KEY,
    cliente              VARCHAR(120)   NOT NULL,
    valor_total          NUMERIC(12, 2) NOT NULL,
    status               VARCHAR(30)    NOT NULL,
    motivo_cancelamento  VARCHAR(30),
    estoque_liberado_em  TIMESTAMPTZ,
    criado_em            TIMESTAMPTZ    NOT NULL,
    atualizado_em        TIMESTAMPTZ    NOT NULL,
    versao               BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT ck_pedidos_status CHECK (status IN ('PENDENTE', 'ESTOQUE_RESERVADO', 'CONFIRMADO', 'CANCELADO'))
);

CREATE TABLE pedido_itens (
    pedido_id       UUID           NOT NULL REFERENCES pedidos (id),
    sku             VARCHAR(50)    NOT NULL,
    quantidade      INTEGER        NOT NULL CHECK (quantidade > 0),
    preco_unitario  NUMERIC(12, 2) NOT NULL CHECK (preco_unitario > 0)
);

CREATE INDEX ix_pedido_itens_pedido ON pedido_itens (pedido_id);

-- Outbox: eventos gravados na mesma transação da mudança de estado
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

-- Índice parcial: a varredura só olha o que ainda não foi publicado
CREATE INDEX ix_outbox_pendentes ON outbox (created_at) WHERE published_at IS NULL;

-- Consumidor idempotente: ids dos eventos já processados
CREATE TABLE processed_events (
    event_id      UUID PRIMARY KEY,
    processed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
