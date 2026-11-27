package io.github.gabrieltbernardes.saga.order.api.dto;

import io.github.gabrieltbernardes.saga.order.domain.MotivoCancelamento;
import io.github.gabrieltbernardes.saga.order.domain.Pedido;
import io.github.gabrieltbernardes.saga.order.domain.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param estoqueLiberado {@code true} quando o estoque confirmou a devolução da reserva (compensação concluída)
 */
public record PedidoResponse(
        UUID id,
        String cliente,
        List<Item> itens,
        BigDecimal valorTotal,
        StatusPedido status,
        MotivoCancelamento motivoCancelamento,
        boolean estoqueLiberado,
        Instant criadoEm,
        Instant atualizadoEm) {

    public record Item(String sku, int quantidade, BigDecimal precoUnitario) {
    }

    public static PedidoResponse de(Pedido p) {
        return new PedidoResponse(
                p.id(),
                p.cliente(),
                p.itens().stream().map(i -> new Item(i.sku(), i.quantidade(), i.precoUnitario())).toList(),
                p.valorTotal(),
                p.status(),
                p.motivoCancelamento(),
                p.estoqueLiberadoEm() != null,
                p.criadoEm(),
                p.atualizadoEm());
    }
}
