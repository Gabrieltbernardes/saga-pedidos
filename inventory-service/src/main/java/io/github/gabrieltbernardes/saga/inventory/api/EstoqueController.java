package io.github.gabrieltbernardes.saga.inventory.api;

import io.github.gabrieltbernardes.saga.inventory.application.EstoqueService;
import io.github.gabrieltbernardes.saga.inventory.application.ProdutoNaoEncontradoException;
import io.github.gabrieltbernardes.saga.inventory.domain.Produto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Consulta de estoque, só leitura. Serve para quem testa o projeto conferir a compensação;
 * os serviços nunca chamam esta API entre si (toda a comunicação é por eventos).
 */
@RestController
@RequestMapping("/estoque")
public class EstoqueController {

    public record ProdutoResponse(String sku, String nome, int quantidadeDisponivel) {
        static ProdutoResponse de(Produto p) {
            return new ProdutoResponse(p.sku(), p.nome(), p.quantidadeDisponivel());
        }
    }

    private final EstoqueService service;

    public EstoqueController(EstoqueService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProdutoResponse> listar() {
        return service.listar().stream().map(ProdutoResponse::de).toList();
    }

    @GetMapping("/{sku}")
    public ProdutoResponse consultar(@PathVariable String sku) {
        return ProdutoResponse.de(service.consultar(sku));
    }

    @ExceptionHandler(ProdutoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(ProdutoNaoEncontradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Produto não encontrado");
        return problema;
    }
}
