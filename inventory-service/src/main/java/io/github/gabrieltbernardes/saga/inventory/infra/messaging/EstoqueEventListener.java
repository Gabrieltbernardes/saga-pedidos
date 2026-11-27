package io.github.gabrieltbernardes.saga.inventory.infra.messaging;

import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.inventory.application.EstoqueService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class EstoqueEventListener {

    private final EventMapper eventMapper;
    private final EstoqueService service;

    EstoqueEventListener(EventMapper eventMapper, EstoqueService service) {
        this.eventMapper = eventMapper;
        this.service = service;
    }

    @KafkaListener(topics = Topicos.PEDIDOS_CRIADO)
    void pedidoCriado(String mensagem) {
        service.reservarParaPedido(eventMapper.ler(mensagem));
    }

    /** Compensação: o pagamento foi recusado, então a reserva volta para o estoque. */
    @KafkaListener(topics = Topicos.PAGAMENTOS_RECUSADO)
    void pagamentoRecusado(String mensagem) {
        service.liberarReserva(eventMapper.ler(mensagem));
    }
}
