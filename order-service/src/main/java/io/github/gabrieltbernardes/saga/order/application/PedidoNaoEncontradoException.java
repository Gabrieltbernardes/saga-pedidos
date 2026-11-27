package io.github.gabrieltbernardes.saga.order.application;

import io.github.gabrieltbernardes.saga.events.ErroPermanenteException;

import java.util.UUID;

/** Pedido inexistente: na API vira 404; num evento, é erro permanente e vai direto para a DLT. */
public class PedidoNaoEncontradoException extends ErroPermanenteException {

    public PedidoNaoEncontradoException(UUID id) {
        super("Pedido " + id + " não encontrado");
    }
}
