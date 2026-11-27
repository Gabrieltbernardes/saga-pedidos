package io.github.gabrieltbernardes.saga.inventory.infra.persistence;

import io.github.gabrieltbernardes.saga.inventory.domain.Produto;
import io.github.gabrieltbernardes.saga.inventory.domain.Produtos;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
class ProdutosJpaAdapter implements Produtos {

    private final ProdutoJpaRepository repository;

    ProdutosJpaAdapter(ProdutoJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<String, Produto> buscarParaAtualizar(Collection<String> skus) {
        Map<String, Produto> porSku = new LinkedHashMap<>();
        repository.buscarParaAtualizar(skus).forEach(e -> porSku.put(e.getSku(), paraDominio(e)));
        return porSku;
    }

    @Override
    public void salvar(Collection<Produto> produtos) {
        for (Produto produto : produtos) {
            // Mesma transação do buscarParaAtualizar: a entidade já está carregada e travada
            ProdutoEntity entity = repository.findById(produto.sku())
                    .orElseThrow(() -> new IllegalStateException("Produto " + produto.sku() + " sumiu"));
            entity.setQuantidadeDisponivel(produto.quantidadeDisponivel());
        }
    }

    @Override
    public Optional<Produto> buscar(String sku) {
        return repository.findById(sku).map(ProdutosJpaAdapter::paraDominio);
    }

    @Override
    public List<Produto> listar() {
        return repository.findAllByOrderBySku().stream().map(ProdutosJpaAdapter::paraDominio).toList();
    }

    private static Produto paraDominio(ProdutoEntity e) {
        return new Produto(e.getSku(), e.getNome(), e.getQuantidadeDisponivel());
    }
}
