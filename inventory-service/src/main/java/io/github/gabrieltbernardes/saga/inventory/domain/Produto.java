package io.github.gabrieltbernardes.saga.inventory.domain;

import java.util.Objects;

/** Produto em estoque. Invariante: a quantidade disponível nunca fica negativa. */
public class Produto {

    private final String sku;
    private final String nome;
    private int quantidadeDisponivel;

    public Produto(String sku, String nome, int quantidadeDisponivel) {
        this.sku = Objects.requireNonNull(sku);
        this.nome = nome;
        if (quantidadeDisponivel < 0) {
            throw new IllegalArgumentException("quantidade disponível não pode ser negativa");
        }
        this.quantidadeDisponivel = quantidadeDisponivel;
    }

    public boolean temDisponivel(int quantidade) {
        return quantidade <= quantidadeDisponivel;
    }

    public void reservar(int quantidade) {
        exigirPositiva(quantidade);
        if (!temDisponivel(quantidade)) {
            throw new EstoqueInsuficienteException(sku, quantidade, quantidadeDisponivel);
        }
        quantidadeDisponivel -= quantidade;
    }

    public void liberar(int quantidade) {
        exigirPositiva(quantidade);
        quantidadeDisponivel += quantidade;
    }

    private static void exigirPositiva(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser maior que zero");
        }
    }

    public String sku() {
        return sku;
    }

    public String nome() {
        return nome;
    }

    public int quantidadeDisponivel() {
        return quantidadeDisponivel;
    }
}
