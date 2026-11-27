package io.github.gabrieltbernardes.saga.events.payload;

import java.math.BigDecimal;
import java.util.List;

public record PedidoCriadoPayload(String cliente, List<ItemPayload> itens, BigDecimal valorTotal) {
}
