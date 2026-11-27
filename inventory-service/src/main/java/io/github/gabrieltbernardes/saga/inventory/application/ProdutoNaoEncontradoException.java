package io.github.gabrieltbernardes.saga.inventory.application;

public class ProdutoNaoEncontradoException extends RuntimeException {

    public ProdutoNaoEncontradoException(String sku) {
        super("Produto " + sku + " não encontrado");
    }
}
