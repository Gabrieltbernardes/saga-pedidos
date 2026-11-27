package io.github.gabrieltbernardes.saga.inventory.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Reserva de estoque de um pedido. Guarda o que foi tirado do estoque para poder devolver (compensação). */
public class Reserva {

    private final UUID id;
    private final UUID pedidoId;
    private final List<ItemReservado> itens;
    private final Instant criadaEm;
    private StatusReserva status;
    private Instant atualizadaEm;

    private Reserva(UUID id, UUID pedidoId, List<ItemReservado> itens, StatusReserva status,
                    Instant criadaEm, Instant atualizadaEm) {
        this.id = Objects.requireNonNull(id);
        this.pedidoId = Objects.requireNonNull(pedidoId);
        this.itens = List.copyOf(itens);
        this.status = Objects.requireNonNull(status);
        this.criadaEm = criadaEm;
        this.atualizadaEm = atualizadaEm;
    }

    static Reserva nova(UUID pedidoId, List<ItemReservado> itens) {
        Instant agora = Instant.now();
        return new Reserva(UUID.randomUUID(), pedidoId, itens, StatusReserva.RESERVADA, agora, agora);
    }

    public static Reserva reconstituir(UUID id, UUID pedidoId, List<ItemReservado> itens, StatusReserva status,
                                       Instant criadaEm, Instant atualizadaEm) {
        return new Reserva(id, pedidoId, itens, status, criadaEm, atualizadaEm);
    }

    /**
     * Devolve ao estoque tudo o que foi reservado. Uma reserva já liberada não é liberada de novo,
     * o que impede somar o estoque duas vezes.
     *
     * @param produtos produtos da reserva, indexados por SKU
     */
    public void liberar(Map<String, Produto> produtos) {
        if (status == StatusReserva.LIBERADA) {
            throw new IllegalStateException("A reserva do pedido " + pedidoId + " já foi liberada");
        }
        for (ItemReservado item : itens) {
            Produto produto = produtos.get(item.sku());
            if (produto == null) {
                throw new IllegalStateException("Produto " + item.sku() + " da reserva não encontrado");
            }
            produto.liberar(item.quantidade());
        }
        status = StatusReserva.LIBERADA;
        atualizadaEm = Instant.now();
    }

    public UUID id() {
        return id;
    }

    public UUID pedidoId() {
        return pedidoId;
    }

    public List<ItemReservado> itens() {
        return itens;
    }

    public StatusReserva status() {
        return status;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public Instant atualizadaEm() {
        return atualizadaEm;
    }
}
