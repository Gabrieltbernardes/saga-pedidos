package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import io.github.gabrieltbernardes.saga.inventory.domain.ItemReservado;
import io.github.gabrieltbernardes.saga.inventory.domain.Reserva;
import io.github.gabrieltbernardes.saga.inventory.domain.Reservas;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
class ReservasJpaAdapter implements Reservas {

    private final ReservaJpaRepository repository;

    ReservasJpaAdapter(ReservaJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void salvar(Reserva reserva) {
        ReservaEntity entity = repository.findById(reserva.id()).orElseGet(() -> {
            ReservaEntity nova = new ReservaEntity(reserva.id(), reserva.pedidoId(), reserva.criadaEm());
            reserva.itens().forEach(i -> nova.getItens().add(new ItemReservadoEmbeddable(i.sku(), i.quantidade())));
            return nova;
        });
        entity.setStatus(reserva.status());
        entity.setAtualizadaEm(reserva.atualizadaEm());
        repository.save(entity);
    }

    @Override
    public Optional<Reserva> buscarPorPedido(UUID pedidoId) {
        return repository.findByPedidoId(pedidoId).map(ReservasJpaAdapter::paraDominio);
    }

    private static Reserva paraDominio(ReservaEntity e) {
        var itens = e.getItens().stream().map(i -> new ItemReservado(i.getSku(), i.getQuantidade())).toList();
        return Reserva.reconstituir(e.getId(), e.getPedidoId(), itens, e.getStatus(), e.getCriadaEm(), e.getAtualizadaEm());
    }
}
