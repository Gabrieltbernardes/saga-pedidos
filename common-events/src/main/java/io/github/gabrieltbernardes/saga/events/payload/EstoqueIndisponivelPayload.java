package io.github.gabrieltbernardes.saga.events.payload;

import java.util.List;

public record EstoqueIndisponivelPayload(String motivo, List<String> skusIndisponiveis) {
}
