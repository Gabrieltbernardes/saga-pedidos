package io.github.gabrieltbernardes.saga.payment.infra.messaging;

import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.payment.application.PagamentoService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
class PagamentoEventListener {

    private final EventMapper eventMapper;
    private final PagamentoService service;

    PagamentoEventListener(EventMapper eventMapper, PagamentoService service) {
        this.eventMapper = eventMapper;
        this.service = service;
    }

    @KafkaListener(topics = Topicos.ESTOQUE_RESERVADO)
    void estoqueReservado(String mensagem) {
        service.processar(eventMapper.ler(mensagem));
    }
}
