package io.github.gabrieltbernardes.saga.inventory.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Regra de reserva: tudo ou nada. Primeiro confere todos os itens; só se todos tiverem estoque
 * é que alguma quantidade sai. Assim um pedido nunca fica com reserva parcial.
 */
public final class ReservaDeEstoque {

    public sealed interface Resultado permits Reservado, Indisponivel {
    }

    public record Reservado(Reserva reserva) implements Resultado {
    }

    public record Indisponivel(List<String> skusIndisponiveis) implements Resultado {
    }

    private ReservaDeEstoque() {
    }

    /**
     * @param solicitados itens do pedido (o mesmo SKU pode aparecer mais de uma vez)
     * @param produtos    produtos encontrados, indexados por SKU; SKU ausente conta como indisponível
     */
    public static Resultado reservar(UUID pedidoId, List<ItemReservado> solicitados, Map<String, Produto> produtos) {
        Map<String, Integer> porSku = agruparPorSku(solicitados);

        List<String> indisponiveis = new ArrayList<>();
        porSku.forEach((sku, quantidade) -> {
            Produto produto = produtos.get(sku);
            if (produto == null || !produto.temDisponivel(quantidade)) {
                indisponiveis.add(sku);
            }
        });
        if (!indisponiveis.isEmpty()) {
            return new Indisponivel(List.copyOf(indisponiveis));
        }

        List<ItemReservado> reservados = new ArrayList<>();
        porSku.forEach((sku, quantidade) -> {
            produtos.get(sku).reservar(quantidade);
            reservados.add(new ItemReservado(sku, quantidade));
        });
        return new Reservado(Reserva.nova(pedidoId, reservados));
    }

    private static Map<String, Integer> agruparPorSku(List<ItemReservado> itens) {
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("o pedido não tem itens");
        }
        Map<String, Integer> porSku = new LinkedHashMap<>();
        for (ItemReservado item : itens) {
            porSku.merge(item.sku(), item.quantidade(), Integer::sum);
        }
        return porSku;
    }
}
