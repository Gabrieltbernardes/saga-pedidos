package io.github.gabrieltbernardes.saga.payment.domain;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Simulação da cobrança. Recusa quando:
 * <ul>
 *   <li>o valor passa de R$ 1.000,00 ({@link MotivoRecusa#LIMITE_EXCEDIDO});</li>
 *   <li>o cliente se chama "recusar" ({@link MotivoRecusa#CLIENTE_RECUSADO}).</li>
 * </ul>
 * Assim quem testa o projeto dispara a compensação com um único curl.
 */
public final class RegraDeAprovacao {

    public static final BigDecimal LIMITE = new BigDecimal("1000.00");
    public static final String CLIENTE_QUE_SEMPRE_RECUSA = "recusar";

    private RegraDeAprovacao() {
    }

    /** @return o motivo da recusa, ou vazio se o pagamento for aprovado */
    public static Optional<MotivoRecusa> avaliar(String cliente, BigDecimal valor) {
        if (valor == null || valor.signum() <= 0) {
            throw new IllegalArgumentException("valor do pagamento deve ser positivo");
        }
        if (cliente != null && CLIENTE_QUE_SEMPRE_RECUSA.equalsIgnoreCase(cliente.strip())) {
            return Optional.of(MotivoRecusa.CLIENTE_RECUSADO);
        }
        if (valor.compareTo(LIMITE) > 0) {
            return Optional.of(MotivoRecusa.LIMITE_EXCEDIDO);
        }
        return Optional.empty();
    }
}
