package io.github.gabrieltbernardes.saga.payment.infra.persistence;

import io.github.gabrieltbernardes.saga.payment.domain.Pagamento;
import io.github.gabrieltbernardes.saga.payment.domain.Pagamentos;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
class PagamentosJpaAdapter implements Pagamentos {

    private final PagamentoJpaRepository repository;

    PagamentosJpaAdapter(PagamentoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void salvar(Pagamento pagamento) {
        repository.save(PagamentoEntity.de(pagamento));
    }

    @Override
    public Optional<Pagamento> buscarPorPedido(UUID pedidoId) {
        return repository.findByPedidoId(pedidoId).map(PagamentoEntity::paraDominio);
    }
}
