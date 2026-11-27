package io.github.gabrieltbernardes.saga.order.domain;

import java.util.Optional;
import java.util.UUID;

/** Porta de persistência do pedido; a implementação JPA fica em {@code infra}. */
public interface Pedidos {

    void salvar(Pedido pedido);

    Optional<Pedido> buscar(UUID id);
}
