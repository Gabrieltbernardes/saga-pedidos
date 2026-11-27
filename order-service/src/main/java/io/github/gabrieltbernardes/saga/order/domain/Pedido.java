package io.github.gabrieltbernardes.saga.order.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Agregado do pedido. Toda mudança de status passa por {@link #transicionar}, que consulta a
 * máquina de estados em {@link StatusPedido} e rejeita transições inválidas.
 */
public class Pedido {

    private final UUID id;
    private final String cliente;
    private final List<ItemPedido> itens;
    private final BigDecimal valorTotal;
    private final Instant criadoEm;
    private StatusPedido status;
    private MotivoCancelamento motivoCancelamento;
    private Instant estoqueLiberadoEm;
    private Instant atualizadoEm;

    private Pedido(UUID id, String cliente, List<ItemPedido> itens, BigDecimal valorTotal, StatusPedido status,
                   MotivoCancelamento motivoCancelamento, Instant estoqueLiberadoEm, Instant criadoEm,
                   Instant atualizadoEm) {
        this.id = Objects.requireNonNull(id);
        this.cliente = cliente;
        this.itens = List.copyOf(itens);
        this.valorTotal = valorTotal;
        this.status = Objects.requireNonNull(status);
        this.motivoCancelamento = motivoCancelamento;
        this.estoqueLiberadoEm = estoqueLiberadoEm;
        this.criadoEm = criadoEm;
        this.atualizadoEm = atualizadoEm;
    }

    public static Pedido criar(String cliente, List<ItemPedido> itens) {
        if (cliente == null || cliente.isBlank()) {
            throw new IllegalArgumentException("cliente é obrigatório");
        }
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("o pedido precisa de pelo menos um item");
        }
        BigDecimal total = itens.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        Instant agora = Instant.now();
        return new Pedido(UUID.randomUUID(), cliente.strip(), itens, total, StatusPedido.PENDENTE,
                null, null, agora, agora);
    }

    /** Recria o pedido a partir do que está gravado (usado pela camada de persistência). */
    public static Pedido reconstituir(UUID id, String cliente, List<ItemPedido> itens, BigDecimal valorTotal,
                                      StatusPedido status, MotivoCancelamento motivoCancelamento,
                                      Instant estoqueLiberadoEm, Instant criadoEm, Instant atualizadoEm) {
        return new Pedido(id, cliente, itens, valorTotal, status, motivoCancelamento, estoqueLiberadoEm,
                criadoEm, atualizadoEm);
    }

    public void marcarEstoqueReservado() {
        transicionar(StatusPedido.ESTOQUE_RESERVADO);
    }

    public void confirmar() {
        transicionar(StatusPedido.CONFIRMADO);
    }

    public void cancelar(MotivoCancelamento motivo) {
        Objects.requireNonNull(motivo, "motivo do cancelamento é obrigatório");
        transicionar(StatusPedido.CANCELADO);
        this.motivoCancelamento = motivo;
    }

    /**
     * Registra que o estoque confirmou a devolução da reserva (fim da compensação).
     * Não muda o status: o EstoqueLiberado pode chegar antes ou depois do PagamentoRecusado,
     * já que vêm de tópicos diferentes.
     */
    public void registrarEstoqueLiberado() {
        if (estoqueLiberadoEm == null) {
            estoqueLiberadoEm = Instant.now();
            atualizadoEm = estoqueLiberadoEm;
        }
    }

    private void transicionar(StatusPedido destino) {
        if (!status.podeIrPara(destino)) {
            throw new TransicaoInvalidaException(status, destino);
        }
        status = destino;
        atualizadoEm = Instant.now();
    }

    public UUID id() {
        return id;
    }

    public String cliente() {
        return cliente;
    }

    public List<ItemPedido> itens() {
        return itens;
    }

    public BigDecimal valorTotal() {
        return valorTotal;
    }

    public StatusPedido status() {
        return status;
    }

    public MotivoCancelamento motivoCancelamento() {
        return motivoCancelamento;
    }

    public Instant estoqueLiberadoEm() {
        return estoqueLiberadoEm;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant atualizadoEm() {
        return atualizadoEm;
    }
}
