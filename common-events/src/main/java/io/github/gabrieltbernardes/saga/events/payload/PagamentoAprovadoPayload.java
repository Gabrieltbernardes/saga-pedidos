package io.github.gabrieltbernardes.saga.events.payload;

import java.math.BigDecimal;
import java.util.UUID;

public record PagamentoAprovadoPayload(UUID pagamentoId, BigDecimal valor) {
}
