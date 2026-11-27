package io.github.gabrieltbernardes.saga.events;

import java.util.List;

/** Nomes dos tópicos da saga. Cada tópico tem um par {@code <tópico>.DLT} para mensagens que falharam. */
public final class Topicos {

    public static final String PEDIDOS_CRIADO = "pedidos.criado";
    public static final String ESTOQUE_RESERVADO = "estoque.reservado";
    public static final String ESTOQUE_INDISPONIVEL = "estoque.indisponivel";
    public static final String PAGAMENTOS_APROVADO = "pagamentos.aprovado";
    public static final String PAGAMENTOS_RECUSADO = "pagamentos.recusado";
    public static final String ESTOQUE_LIBERADO = "estoque.liberado";

    public static final String SUFIXO_DLT = ".DLT";

    public static final List<String> TODOS = List.of(
            PEDIDOS_CRIADO,
            ESTOQUE_RESERVADO,
            ESTOQUE_INDISPONIVEL,
            PAGAMENTOS_APROVADO,
            PAGAMENTOS_RECUSADO,
            ESTOQUE_LIBERADO);

    private Topicos() {
    }

    public static String dlt(String topico) {
        return topico + SUFIXO_DLT;
    }
}
