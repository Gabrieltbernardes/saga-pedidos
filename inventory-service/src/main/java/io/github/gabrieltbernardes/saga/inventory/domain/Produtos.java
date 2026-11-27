package io.github.gabrieltbernardes.saga.inventory.domain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Porta de persistência dos produtos. */
public interface Produtos {

    /** Carrega os produtos com lock de escrita, para duas reservas simultâneas não venderem a mesma unidade. */
    Map<String, Produto> buscarParaAtualizar(Collection<String> skus);

    void salvar(Collection<Produto> produtos);

    Optional<Produto> buscar(String sku);

    List<Produto> listar();
}
