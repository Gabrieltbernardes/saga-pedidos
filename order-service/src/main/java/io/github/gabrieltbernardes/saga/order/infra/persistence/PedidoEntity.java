package io.github.gabrieltbernardes.saga.order.infra.persistence;

import io.github.gabrieltbernardes.saga.order.domain.MotivoCancelamento;
import io.github.gabrieltbernardes.saga.order.domain.StatusPedido;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Mapeamento JPA do pedido. O {@code @Version} protege contra atualizações concorrentes:
 * o order-service consome cinco tópicos, e dois eventos do mesmo pedido podem ser processados
 * ao mesmo tempo em threads diferentes. Quem perder a corrida recebe um conflito de versão,
 * que é um erro transitório e passa pelo retry.
 */
@Entity
@Table(name = "pedidos")
public class PedidoEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String cliente;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "pedido_itens", joinColumns = @JoinColumn(name = "pedido_id"))
    private List<ItemPedidoEmbeddable> itens = new ArrayList<>();

    @Column(name = "valor_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPedido status;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_cancelamento", length = 30)
    private MotivoCancelamento motivoCancelamento;

    @Column(name = "estoque_liberado_em")
    private Instant estoqueLiberadoEm;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /** Wrapper (e não {@code long}) para o Spring Data saber que versão nula = entidade nova = INSERT. */
    @Version
    private Long versao;

    protected PedidoEntity() {
        // JPA
    }

    PedidoEntity(UUID id) {
        this.id = id;
    }

    UUID getId() {
        return id;
    }

    String getCliente() {
        return cliente;
    }

    void setCliente(String cliente) {
        this.cliente = cliente;
    }

    List<ItemPedidoEmbeddable> getItens() {
        return itens;
    }

    BigDecimal getValorTotal() {
        return valorTotal;
    }

    void setValorTotal(BigDecimal valorTotal) {
        this.valorTotal = valorTotal;
    }

    StatusPedido getStatus() {
        return status;
    }

    void setStatus(StatusPedido status) {
        this.status = status;
    }

    MotivoCancelamento getMotivoCancelamento() {
        return motivoCancelamento;
    }

    void setMotivoCancelamento(MotivoCancelamento motivoCancelamento) {
        this.motivoCancelamento = motivoCancelamento;
    }

    Instant getEstoqueLiberadoEm() {
        return estoqueLiberadoEm;
    }

    void setEstoqueLiberadoEm(Instant estoqueLiberadoEm) {
        this.estoqueLiberadoEm = estoqueLiberadoEm;
    }

    Instant getCriadoEm() {
        return criadoEm;
    }

    void setCriadoEm(Instant criadoEm) {
        this.criadoEm = criadoEm;
    }

    Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    void setAtualizadoEm(Instant atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }
}
