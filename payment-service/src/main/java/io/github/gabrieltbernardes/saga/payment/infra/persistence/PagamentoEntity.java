package io.github.gabrieltbernardes.saga.payment.infra.persistence;

import io.github.gabrieltbernardes.saga.payment.domain.MotivoRecusa;
import io.github.gabrieltbernardes.saga.payment.domain.Pagamento;
import io.github.gabrieltbernardes.saga.payment.domain.StatusPagamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pagamentos")
public class PagamentoEntity {

    @Id
    private UUID id;

    @Column(name = "pedido_id", nullable = false, unique = true)
    private UUID pedidoId;

    @Column(length = 120)
    private String cliente;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPagamento status;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_recusa", length = 30)
    private MotivoRecusa motivoRecusa;

    @Column(name = "processado_em", nullable = false)
    private Instant processadoEm;

    /** Versão nula = entidade nova: o Spring Data faz INSERT direto. */
    @Version
    private Long versao;

    protected PagamentoEntity() {
        // JPA
    }

    static PagamentoEntity de(Pagamento p) {
        PagamentoEntity e = new PagamentoEntity();
        e.id = p.id();
        e.pedidoId = p.pedidoId();
        e.cliente = p.cliente();
        e.valor = p.valor();
        e.status = p.status();
        e.motivoRecusa = p.motivoRecusa();
        e.processadoEm = p.processadoEm();
        return e;
    }

    Pagamento paraDominio() {
        return new Pagamento(id, pedidoId, cliente, valor, status, motivoRecusa, processadoEm);
    }
}
