package io.github.gabrieltbernardes.saga.inventory.domain;

import java.util.Optional;
import java.util.UUID;

/** Porta de persistência das reservas. */
public interface Reservas {

    void salvar(Reserva reserva);

    Optional<Reserva> buscarPorPedido(UUID pedidoId);
}
