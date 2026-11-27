package io.github.gabrieltbernardes.saga.payment.domain;

import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos pagamentos. */
public interface Pagamentos {

    void salvar(Pagamento pagamento);

    Optional<Pagamento> buscarPorPedido(UUID pedidoId);
}
