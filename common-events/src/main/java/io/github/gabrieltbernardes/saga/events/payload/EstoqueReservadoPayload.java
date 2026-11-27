package io.github.gabrieltbernardes.saga.events.payload;

import java.math.BigDecimal;
import java.util.List;

/**
 * Carrega cliente e valor porque o pagamento só escuta este evento: na coreografia,
 * cada evento leva o que o próximo passo precisa, já que ninguém consulta o outro por HTTP.
 */
public record EstoqueReservadoPayload(String cliente, BigDecimal valorTotal, List<ItemPayload> itens) {
}
