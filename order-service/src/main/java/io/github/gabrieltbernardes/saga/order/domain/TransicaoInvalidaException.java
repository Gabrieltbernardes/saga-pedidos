package io.github.gabrieltbernardes.saga.order.domain;

public class TransicaoInvalidaException extends RuntimeException {

    private final StatusPedido origem;
    private final StatusPedido destino;

    public TransicaoInvalidaException(StatusPedido origem, StatusPedido destino) {
        super("Transição inválida: " + origem + " → " + destino);
        this.origem = origem;
        this.destino = destino;
    }

    public StatusPedido origem() {
        return origem;
    }

    public StatusPedido destino() {
        return destino;
    }
}
