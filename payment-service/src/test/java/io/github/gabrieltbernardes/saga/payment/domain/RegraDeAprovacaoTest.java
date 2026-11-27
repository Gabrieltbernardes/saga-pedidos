package io.github.gabrieltbernardes.saga.payment.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegraDeAprovacaoTest {

    @ParameterizedTest(name = "cliente={0}, valor={1} → {2}")
    @CsvSource({
            "Ana,      0.01,    APROVADO",
            "Ana,      999.99,  APROVADO",
            "Ana,      1000.00, APROVADO",
            "Ana,      1000.01, LIMITE_EXCEDIDO",
            "Ana,      1500.00, LIMITE_EXCEDIDO",
            "recusar,  10.00,   CLIENTE_RECUSADO",
            "RECUSAR,  10.00,   CLIENTE_RECUSADO",
            "recusar,  5000.00, CLIENTE_RECUSADO"
    })
    void decide_pela_regra_simulada(String cliente, BigDecimal valor, String esperado) {
        var resultado = RegraDeAprovacao.avaliar(cliente, valor);

        assertThat(resultado.map(Enum::name).orElse("APROVADO")).isEqualTo(esperado);
    }

    @Test
    void valor_deve_ser_positivo() {
        assertThatThrownBy(() -> RegraDeAprovacao.avaliar("Ana", BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pagamento_aprovado_nao_tem_motivo_e_recusado_tem() {
        Pagamento aprovado = Pagamento.processar(UUID.randomUUID(), "Ana", new BigDecimal("300.00"));
        Pagamento recusado = Pagamento.processar(UUID.randomUUID(), "Ana", new BigDecimal("1500.00"));

        assertThat(aprovado.aprovado()).isTrue();
        assertThat(aprovado.motivoRecusa()).isNull();
        assertThat(recusado.status()).isEqualTo(StatusPagamento.RECUSADO);
        assertThat(recusado.motivoRecusa()).isEqualTo(MotivoRecusa.LIMITE_EXCEDIDO);
    }
}
