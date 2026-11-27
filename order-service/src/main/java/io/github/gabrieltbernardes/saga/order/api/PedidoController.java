package io.github.gabrieltbernardes.saga.order.api;

import io.github.gabrieltbernardes.saga.order.api.dto.CriarPedidoRequest;
import io.github.gabrieltbernardes.saga.order.api.dto.PedidoResponse;
import io.github.gabrieltbernardes.saga.order.application.PedidoService;
import io.github.gabrieltbernardes.saga.order.domain.Pedido;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/**
 * O POST responde 202 (Accepted): o pedido foi gravado como PENDENTE, mas o resultado
 * depende da saga, que roda de forma assíncrona. O cliente acompanha pelo GET.
 */
@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PedidoResponse> criar(@Valid @RequestBody CriarPedidoRequest request) {
        Pedido pedido = service.criar(request.cliente(), request.itensDominio());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(pedido.id()).toUri();
        return ResponseEntity.accepted().location(location).body(PedidoResponse.de(pedido));
    }

    @GetMapping("/{id}")
    public PedidoResponse buscar(@PathVariable UUID id) {
        return PedidoResponse.de(service.buscar(id));
    }
}
