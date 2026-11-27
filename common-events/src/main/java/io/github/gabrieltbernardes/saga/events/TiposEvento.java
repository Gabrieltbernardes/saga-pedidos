package io.github.gabrieltbernardes.saga.events;

/** Valores do campo {@code type} do envelope. */
public final class TiposEvento {

    public static final String PEDIDO_CRIADO = "PedidoCriado";
    public static final String ESTOQUE_RESERVADO = "EstoqueReservado";
    public static final String ESTOQUE_INDISPONIVEL = "EstoqueIndisponivel";
    public static final String PAGAMENTO_APROVADO = "PagamentoAprovado";
    public static final String PAGAMENTO_RECUSADO = "PagamentoRecusado";
    public static final String ESTOQUE_LIBERADO = "EstoqueLiberado";

    private TiposEvento() {
    }
}
