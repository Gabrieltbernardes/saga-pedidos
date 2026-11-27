package io.github.gabrieltbernardes.saga.inventory.application;

import io.github.gabrieltbernardes.saga.events.ErroPermanenteException;

import java.util.UUID;

/** PagamentoRecusado de um pedido sem reserva: não adianta repetir, vai direto para a DLT. */
public class ReservaNaoEncontradaException extends ErroPermanenteException {

    public ReservaNaoEncontradaException(UUID pedidoId) {
        super("Nenhuma reserva encontrada para o pedido " + pedidoId);
    }
}
