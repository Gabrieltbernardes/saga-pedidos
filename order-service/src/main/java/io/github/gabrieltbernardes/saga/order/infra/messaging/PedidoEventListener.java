package io.github.gabrieltbernardes.saga.order.infra.messaging;

import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.order.application.PedidoService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Entrada dos eventos que o order-service escuta. Só traduz a mensagem e delega:
 * idempotência, transação e regras ficam no {@link PedidoService}.
 */
@Component
class PedidoEventListener {

    private final EventMapper eventMapper;
    private final PedidoService service;

    PedidoEventListener(EventMapper eventMapper, PedidoService service) {
        this.eventMapper = eventMapper;
        this.service = service;
    }

    @KafkaListener(topics = Topicos.ESTOQUE_RESERVADO)
    void estoqueReservado(String mensagem) {
        service.registrarEstoqueReservado(eventMapper.ler(mensagem));
    }

    @KafkaListener(topics = Topicos.ESTOQUE_INDISPONIVEL)
    void estoqueIndisponivel(String mensagem) {
        service.registrarEstoqueIndisponivel(eventMapper.ler(mensagem));
    }

    @KafkaListener(topics = Topicos.PAGAMENTOS_APROVADO)
    void pagamentoAprovado(String mensagem) {
        service.registrarPagamentoAprovado(eventMapper.ler(mensagem));
    }

    @KafkaListener(topics = Topicos.PAGAMENTOS_RECUSADO)
    void pagamentoRecusado(String mensagem) {
        service.registrarPagamentoRecusado(eventMapper.ler(mensagem));
    }

    @KafkaListener(topics = Topicos.ESTOQUE_LIBERADO)
    void estoqueLiberado(String mensagem) {
        service.registrarEstoqueLiberado(eventMapper.ler(mensagem));
    }
}
