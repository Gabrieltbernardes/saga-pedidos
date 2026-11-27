package io.github.gabrieltbernardes.saga.order.infra.persistence;

import io.github.gabrieltbernardes.saga.order.domain.ItemPedido;
import io.github.gabrieltbernardes.saga.order.domain.Pedido;
import io.github.gabrieltbernardes.saga.order.domain.Pedidos;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Traduz o agregado {@link Pedido} (domínio puro) para {@link PedidoEntity} (JPA).
 * Dentro de uma transação, {@code findById} devolve a mesma instância já carregada,
 * então a checagem de versão do {@code @Version} vale para a atualização.
 */
@Repository
class PedidosJpaAdapter implements Pedidos {

    private final PedidoJpaRepository repository;

    PedidosJpaAdapter(PedidoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void salvar(Pedido pedido) {
        PedidoEntity entity = repository.findById(pedido.id()).orElseGet(() -> novo(pedido));
        entity.setStatus(pedido.status());
        entity.setMotivoCancelamento(pedido.motivoCancelamento());
        entity.setEstoqueLiberadoEm(pedido.estoqueLiberadoEm());
        entity.setAtualizadoEm(pedido.atualizadoEm());
        repository.save(entity);
    }

    @Override
    public Optional<Pedido> buscar(UUID id) {
        return repository.findById(id).map(PedidosJpaAdapter::paraDominio);
    }

    private static PedidoEntity novo(Pedido pedido) {
        PedidoEntity entity = new PedidoEntity(pedido.id());
        entity.setCliente(pedido.cliente());
        entity.setValorTotal(pedido.valorTotal());
        entity.setCriadoEm(pedido.criadoEm());
        pedido.itens().forEach(i ->
                entity.getItens().add(new ItemPedidoEmbeddable(i.sku(), i.quantidade(), i.precoUnitario())));
        return entity;
    }

    private static Pedido paraDominio(PedidoEntity e) {
        var itens = e.getItens().stream()
                .map(i -> new ItemPedido(i.getSku(), i.getQuantidade(), i.getPrecoUnitario()))
                .toList();
        return Pedido.reconstituir(e.getId(), e.getCliente(), itens, e.getValorTotal(), e.getStatus(),
                e.getMotivoCancelamento(), e.getEstoqueLiberadoEm(), e.getCriadoEm(), e.getAtualizadoEm());
    }
}
