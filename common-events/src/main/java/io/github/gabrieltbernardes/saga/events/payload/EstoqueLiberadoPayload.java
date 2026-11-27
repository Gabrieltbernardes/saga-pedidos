package io.github.gabrieltbernardes.saga.events.payload;

import java.util.List;

public record EstoqueLiberadoPayload(List<ItemPayload> itens) {
}
