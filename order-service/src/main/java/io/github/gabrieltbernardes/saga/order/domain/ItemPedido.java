package io.github.gabrieltbernardes.saga.order.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record ItemPedido(String sku, int quantidade, BigDecimal precoUnitario) {

    public ItemPedido {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku é obrigatório");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser maior que zero");
        }
        Objects.requireNonNull(precoUnitario, "precoUnitario é obrigatório");
        if (precoUnitario.signum() <= 0) {
            throw new IllegalArgumentException("precoUnitario deve ser maior que zero");
        }
        precoUnitario = precoUnitario.setScale(2, RoundingMode.HALF_EVEN);
    }

    public BigDecimal subtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
