package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "produtos")
public class ProdutoEntity {

    @Id
    @Column(length = 50)
    private String sku;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "quantidade_disponivel", nullable = false)
    private int quantidadeDisponivel;

    protected ProdutoEntity() {
        // JPA
    }

    String getSku() {
        return sku;
    }

    String getNome() {
        return nome;
    }

    int getQuantidadeDisponivel() {
        return quantidadeDisponivel;
    }

    void setQuantidadeDisponivel(int quantidadeDisponivel) {
        this.quantidadeDisponivel = quantidadeDisponivel;
    }
}
