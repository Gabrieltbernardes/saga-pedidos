package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ItemReservadoEmbeddable {

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(nullable = false)
    private int quantidade;

    protected ItemReservadoEmbeddable() {
        // JPA
    }

    ItemReservadoEmbeddable(String sku, int quantidade) {
        this.sku = sku;
        this.quantidade = quantidade;
    }

    String getSku() {
        return sku;
    }

    int getQuantidade() {
        return quantidade;
    }
}
