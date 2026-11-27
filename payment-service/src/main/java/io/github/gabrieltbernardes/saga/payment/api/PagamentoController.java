package io.github.gabrieltbernardes.saga.payment.api;

import io.github.gabrieltbernardes.saga.payment.application.PagamentoService;
import io.github.gabrieltbernardes.saga.payment.domain.Pagamento;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Consulta, só leitura, do pagamento de um pedido (para inspeção; não é usada pelos outros serviços). */
@RestController
@RequestMapping("/pagamentos")
public class PagamentoController {

    private final PagamentoService service;

    public PagamentoController(PagamentoService service) {
        this.service = service;
    }

    @GetMapping("/{pedidoId}")
    public ResponseEntity<Pagamento> buscar(@PathVariable UUID pedidoId) {
        return ResponseEntity.of(service.buscarPorPedido(pedidoId));
    }
}
