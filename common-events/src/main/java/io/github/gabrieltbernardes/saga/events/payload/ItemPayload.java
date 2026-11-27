package io.github.gabrieltbernardes.saga.events.payload;

import java.math.BigDecimal;

/** Item de pedido trafegado nos eventos. {@code precoUnitario} pode vir nulo em eventos do estoque. */
public record ItemPayload(String sku, int quantidade, BigDecimal precoUnitario) {
}
