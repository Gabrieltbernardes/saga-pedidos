package io.github.gabrieltbernardes.saga.inventory.domain;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservaDeEstoqueTest {

    private final UUID pedidoId = UUID.randomUUID();

    private static Map<String, Produto> estoque(Produto... produtos) {
        Map<String, Produto> mapa = new HashMap<>();
        for (Produto p : produtos) {
            mapa.put(p.sku(), p);
        }
        return mapa;
    }

    @Test
    void reserva_todos_os_itens_quando_ha_estoque() {
        var produtos = estoque(new Produto("A", "A", 10), new Produto("B", "B", 1));

        var resultado = ReservaDeEstoque.reservar(pedidoId,
                List.of(new ItemReservado("A", 4), new ItemReservado("B", 1)), produtos);

        assertThat(resultado).isInstanceOf(ReservaDeEstoque.Reservado.class);
        Reserva reserva = ((ReservaDeEstoque.Reservado) resultado).reserva();
        assertThat(reserva.pedidoId()).isEqualTo(pedidoId);
        assertThat(reserva.status()).isEqualTo(StatusReserva.RESERVADA);
        assertThat(reserva.itens()).containsExactly(new ItemReservado("A", 4), new ItemReservado("B", 1));
        assertThat(produtos.get("A").quantidadeDisponivel()).isEqualTo(6);
        assertThat(produtos.get("B").quantidadeDisponivel()).isZero();
    }

    @Test
    void tudo_ou_nada_se_um_item_falta_nenhum_e_reservado() {
        var produtos = estoque(new Produto("A", "A", 10), new Produto("B", "B", 1));

        var resultado = ReservaDeEstoque.reservar(pedidoId,
                List.of(new ItemReservado("A", 4), new ItemReservado("B", 2)), produtos);

        assertThat(resultado).isEqualTo(new ReservaDeEstoque.Indisponivel(List.of("B")));
        assertThat(produtos.get("A").quantidadeDisponivel()).isEqualTo(10);
        assertThat(produtos.get("B").quantidadeDisponivel()).isEqualTo(1);
    }

    @Test
    void sku_desconhecido_conta_como_indisponivel() {
        var resultado = ReservaDeEstoque.reservar(pedidoId,
                List.of(new ItemReservado("NAO-EXISTE", 1)), estoque(new Produto("A", "A", 10)));

        assertThat(resultado).isEqualTo(new ReservaDeEstoque.Indisponivel(List.of("NAO-EXISTE")));
    }

    @Test
    void mesmo_sku_repetido_e_somado_antes_de_conferir() {
        var produtos = estoque(new Produto("A", "A", 5));

        var resultado = ReservaDeEstoque.reservar(pedidoId,
                List.of(new ItemReservado("A", 3), new ItemReservado("A", 3)), produtos);

        assertThat(resultado).isEqualTo(new ReservaDeEstoque.Indisponivel(List.of("A")));
        assertThat(produtos.get("A").quantidadeDisponivel()).isEqualTo(5);
    }

    @Test
    void liberar_devolve_tudo_e_nao_pode_liberar_duas_vezes() {
        var produtos = estoque(new Produto("A", "A", 10), new Produto("B", "B", 3));
        Reserva reserva = ((ReservaDeEstoque.Reservado) ReservaDeEstoque.reservar(pedidoId,
                List.of(new ItemReservado("A", 4), new ItemReservado("B", 3)), produtos)).reserva();

        reserva.liberar(produtos);

        assertThat(reserva.status()).isEqualTo(StatusReserva.LIBERADA);
        assertThat(produtos.get("A").quantidadeDisponivel()).isEqualTo(10);
        assertThat(produtos.get("B").quantidadeDisponivel()).isEqualTo(3);
        assertThatThrownBy(() -> reserva.liberar(produtos)).isInstanceOf(IllegalStateException.class);
        assertThat(produtos.get("A").quantidadeDisponivel()).isEqualTo(10);
    }

    @Test
    void pedido_sem_itens_e_rejeitado() {
        assertThatThrownBy(() -> ReservaDeEstoque.reservar(pedidoId, List.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
