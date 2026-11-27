package io.github.gabrieltbernardes.saga.inventory.domain;

public record ItemReservado(String sku, int quantidade) {

    public ItemReservado {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku é obrigatório");
        }
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser maior que zero");
        }
    }
}
