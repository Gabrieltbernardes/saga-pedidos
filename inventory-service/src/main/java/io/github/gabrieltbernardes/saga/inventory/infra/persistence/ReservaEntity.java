package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import io.github.gabrieltbernardes.saga.inventory.domain.StatusReserva;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reservas")
public class ReservaEntity {

    @Id
    private UUID id;

    @Column(name = "pedido_id", nullable = false, unique = true)
    private UUID pedidoId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "reserva_itens", joinColumns = @JoinColumn(name = "reserva_id"))
    private List<ItemReservadoEmbeddable> itens = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusReserva status;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    @Version
    private Long versao;

    protected ReservaEntity() {
        // JPA
    }

    ReservaEntity(UUID id, UUID pedidoId, Instant criadaEm) {
        this.id = id;
        this.pedidoId = pedidoId;
        this.criadaEm = criadaEm;
    }

    UUID getId() {
        return id;
    }

    UUID getPedidoId() {
        return pedidoId;
    }

    List<ItemReservadoEmbeddable> getItens() {
        return itens;
    }

    StatusReserva getStatus() {
        return status;
    }

    void setStatus(StatusReserva status) {
        this.status = status;
    }

    Instant getCriadaEm() {
        return criadaEm;
    }

    Instant getAtualizadaEm() {
        return atualizadaEm;
    }

    void setAtualizadaEm(Instant atualizadaEm) {
        this.atualizadaEm = atualizadaEm;
    }
}
