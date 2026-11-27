package io.github.gabrieltbernardes.saga.inventory.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdutoTest {

    @Test
    void reservar_diminui_o_disponivel() {
        Produto produto = new Produto("TECLADO-01", "Teclado", 10);

        produto.reservar(3);

        assertThat(produto.quantidadeDisponivel()).isEqualTo(7);
    }

    @Test
    void pode_reservar_exatamente_o_que_tem() {
        Produto produto = new Produto("TECLADO-01", "Teclado", 2);

        produto.reservar(2);

        assertThat(produto.quantidadeDisponivel()).isZero();
    }

    @Test
    void nunca_fica_negativo() {
        Produto produto = new Produto("TECLADO-01", "Teclado", 2);

        assertThatThrownBy(() -> produto.reservar(3))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("solicitado 3, disponível 2");
        assertThat(produto.quantidadeDisponivel()).isEqualTo(2);
    }

    @Test
    void liberar_devolve_ao_estoque() {
        Produto produto = new Produto("TECLADO-01", "Teclado", 5);
        produto.reservar(5);

        produto.liberar(5);

        assertThat(produto.quantidadeDisponivel()).isEqualTo(5);
    }

    @Test
    void quantidade_deve_ser_positiva() {
        Produto produto = new Produto("TECLADO-01", "Teclado", 5);

        assertThatThrownBy(() -> produto.reservar(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> produto.liberar(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Produto("X", "X", -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
