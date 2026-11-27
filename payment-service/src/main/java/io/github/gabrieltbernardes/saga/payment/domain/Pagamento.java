package io.github.gabrieltbernardes.saga.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Resultado imutável de uma tentativa de cobrança. */
public record Pagamento(
        UUID id,
        UUID pedidoId,
        String cliente,
        BigDecimal valor,
        StatusPagamento status,
        MotivoRecusa motivoRecusa,
        Instant processadoEm) {

    public Pagamento {
        Objects.requireNonNull(id);
        Objects.requireNonNull(pedidoId);
        Objects.requireNonNull(valor);
        Objects.requireNonNull(status);
        if (status == StatusPagamento.RECUSADO && motivoRecusa == null) {
            throw new IllegalArgumentException("pagamento recusado precisa de motivo");
        }
        if (status == StatusPagamento.APROVADO && motivoRecusa != null) {
            throw new IllegalArgumentException("pagamento aprovado não tem motivo de recusa");
        }
    }

    public static Pagamento processar(UUID pedidoId, String cliente, BigDecimal valor) {
        var motivo = RegraDeAprovacao.avaliar(cliente, valor);
        return new Pagamento(
                UUID.randomUUID(),
                pedidoId,
                cliente,
                valor,
                motivo.isPresent() ? StatusPagamento.RECUSADO : StatusPagamento.APROVADO,
                motivo.orElse(null),
                Instant.now());
    }

    public boolean aprovado() {
        return status == StatusPagamento.APROVADO;
    }
}
