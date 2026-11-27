package io.github.gabrieltbernardes.saga.events.payload;

import java.math.BigDecimal;
import java.util.UUID;

public record PagamentoRecusadoPayload(UUID pagamentoId, String motivo, BigDecimal valor) {
}
