package io.github.gabrieltbernardes.saga.order.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class ItemPedidoEmbeddable {

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "preco_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoUnitario;

    protected ItemPedidoEmbeddable() {
        // JPA
    }

    ItemPedidoEmbeddable(String sku, int quantidade, BigDecimal precoUnitario) {
        this.sku = sku;
        this.quantidade = quantidade;
        this.precoUnitario = precoUnitario;
    }

    String getSku() {
        return sku;
    }

    int getQuantidade() {
        return quantidade;
    }

    BigDecimal getPrecoUnitario() {
        return precoUnitario;
    }
}
