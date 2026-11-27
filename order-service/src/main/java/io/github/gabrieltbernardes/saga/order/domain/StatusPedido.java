package io.github.gabrieltbernardes.saga.order.domain;

/**
 * Máquina de estados do pedido.
 *
 * <pre>
 * PENDENTE ──▶ ESTOQUE_RESERVADO ──▶ CONFIRMADO
 *    │                │
 *    └──────┬─────────┘
 *           ▼
 *       CANCELADO
 * </pre>
 *
 * CONFIRMADO e CANCELADO são finais: nenhuma transição sai deles.
 */
public enum StatusPedido {

    PENDENTE,
    ESTOQUE_RESERVADO,
    CONFIRMADO,
    CANCELADO;

    public boolean podeIrPara(StatusPedido destino) {
        return switch (this) {
            case PENDENTE -> destino == ESTOQUE_RESERVADO || destino == CANCELADO;
            case ESTOQUE_RESERVADO -> destino == CONFIRMADO || destino == CANCELADO;
            case CONFIRMADO, CANCELADO -> false;
        };
    }

    public boolean finalizado() {
        return this == CONFIRMADO || this == CANCELADO;
    }
}
