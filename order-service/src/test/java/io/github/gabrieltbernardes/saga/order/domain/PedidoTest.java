package io.github.gabrieltbernardes.saga.order.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoTest {

    private static Pedido novoPedido() {
        return Pedido.criar("Ana", List.of(
                new ItemPedido("TECLADO-01", 2, new BigDecimal("150.00")),
                new ItemPedido("MOUSE-01", 1, new BigDecimal("80.50"))));
    }

    @Nested
    class Criacao {

        @Test
        void nasce_pendente_com_total_somado() {
            Pedido pedido = novoPedido();

            assertThat(pedido.status()).isEqualTo(StatusPedido.PENDENTE);
            assertThat(pedido.valorTotal()).isEqualByComparingTo("380.50");
            assertThat(pedido.motivoCancelamento()).isNull();
            assertThat(pedido.id()).isNotNull();
        }

        @Test
        void exige_cliente_e_itens() {
            assertThatThrownBy(() -> Pedido.criar(" ", List.of(new ItemPedido("A", 1, BigDecimal.ONE))))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> Pedido.criar("Ana", List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void item_rejeita_quantidade_e_preco_invalidos() {
            assertThatThrownBy(() -> new ItemPedido("A", 0, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new ItemPedido("A", 1, BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new ItemPedido("", 1, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class CaminhoFeliz {

        @Test
        void pendente_reservado_confirmado() {
            Pedido pedido = novoPedido();

            pedido.marcarEstoqueReservado();
            assertThat(pedido.status()).isEqualTo(StatusPedido.ESTOQUE_RESERVADO);

            pedido.confirmar();
            assertThat(pedido.status()).isEqualTo(StatusPedido.CONFIRMADO);
            assertThat(pedido.status().finalizado()).isTrue();
        }
    }

    @Nested
    class Cancelamento {

        @Test
        void sem_estoque_cancela_a_partir_de_pendente() {
            Pedido pedido = novoPedido();

            pedido.cancelar(MotivoCancelamento.SEM_ESTOQUE);

            assertThat(pedido.status()).isEqualTo(StatusPedido.CANCELADO);
            assertThat(pedido.motivoCancelamento()).isEqualTo(MotivoCancelamento.SEM_ESTOQUE);
        }

        @Test
        void pagamento_recusado_cancela_a_partir_de_estoque_reservado() {
            Pedido pedido = novoPedido();
            pedido.marcarEstoqueReservado();

            pedido.cancelar(MotivoCancelamento.PAGAMENTO_RECUSADO);

            assertThat(pedido.status()).isEqualTo(StatusPedido.CANCELADO);
            assertThat(pedido.motivoCancelamento()).isEqualTo(MotivoCancelamento.PAGAMENTO_RECUSADO);
        }

        @Test
        void registrar_estoque_liberado_nao_muda_status_e_e_idempotente() {
            Pedido pedido = novoPedido();
            pedido.cancelar(MotivoCancelamento.PAGAMENTO_RECUSADO);

            pedido.registrarEstoqueLiberado();
            var primeiraVez = pedido.estoqueLiberadoEm();
            pedido.registrarEstoqueLiberado();

            assertThat(pedido.status()).isEqualTo(StatusPedido.CANCELADO);
            assertThat(pedido.estoqueLiberadoEm()).isNotNull().isEqualTo(primeiraVez);
        }
    }

    @Nested
    class TransicoesInvalidas {

        @Test
        void confirmado_nao_pode_ser_cancelado() {
            Pedido pedido = novoPedido();
            pedido.marcarEstoqueReservado();
            pedido.confirmar();

            assertThatThrownBy(() -> pedido.cancelar(MotivoCancelamento.PAGAMENTO_RECUSADO))
                    .isInstanceOf(TransicaoInvalidaException.class)
                    .hasMessageContaining("CONFIRMADO → CANCELADO");
            assertThat(pedido.status()).isEqualTo(StatusPedido.CONFIRMADO);
            assertThat(pedido.motivoCancelamento()).isNull();
        }

        @Test
        void pendente_nao_pode_ser_confirmado_sem_reserva() {
            Pedido pedido = novoPedido();

            assertThatThrownBy(pedido::confirmar).isInstanceOf(TransicaoInvalidaException.class);
        }

        @Test
        void cancelado_e_final() {
            Pedido pedido = novoPedido();
            pedido.cancelar(MotivoCancelamento.SEM_ESTOQUE);

            assertThatThrownBy(pedido::marcarEstoqueReservado).isInstanceOf(TransicaoInvalidaException.class);
            assertThatThrownBy(pedido::confirmar).isInstanceOf(TransicaoInvalidaException.class);
            assertThatThrownBy(() -> pedido.cancelar(MotivoCancelamento.SEM_ESTOQUE))
                    .isInstanceOf(TransicaoInvalidaException.class);
        }

        @Test
        void reserva_nao_acontece_duas_vezes() {
            Pedido pedido = novoPedido();
            pedido.marcarEstoqueReservado();

            assertThatThrownBy(pedido::marcarEstoqueReservado).isInstanceOf(TransicaoInvalidaException.class);
        }
    }

    @ParameterizedTest(name = "{0} → {1} permitido? {2}")
    @CsvSource({
            "PENDENTE, PENDENTE, false",
            "PENDENTE, ESTOQUE_RESERVADO, true",
            "PENDENTE, CONFIRMADO, false",
            "PENDENTE, CANCELADO, true",
            "ESTOQUE_RESERVADO, PENDENTE, false",
            "ESTOQUE_RESERVADO, ESTOQUE_RESERVADO, false",
            "ESTOQUE_RESERVADO, CONFIRMADO, true",
            "ESTOQUE_RESERVADO, CANCELADO, true",
            "CONFIRMADO, PENDENTE, false",
            "CONFIRMADO, ESTOQUE_RESERVADO, false",
            "CONFIRMADO, CONFIRMADO, false",
            "CONFIRMADO, CANCELADO, false",
            "CANCELADO, PENDENTE, false",
            "CANCELADO, ESTOQUE_RESERVADO, false",
            "CANCELADO, CONFIRMADO, false",
            "CANCELADO, CANCELADO, false"
    })
    void tabela_completa_de_transicoes(StatusPedido origem, StatusPedido destino, boolean permitido) {
        assertThat(origem.podeIrPara(destino)).isEqualTo(permitido);
    }
}
