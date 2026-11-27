package io.github.gabrieltbernardes.saga.inventory.domain;

public class EstoqueInsuficienteException extends RuntimeException {

    public EstoqueInsuficienteException(String sku, int solicitado, int disponivel) {
        super("Estoque insuficiente para " + sku + ": solicitado " + solicitado + ", disponível " + disponivel);
    }
}
