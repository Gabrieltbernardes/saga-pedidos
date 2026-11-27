package io.github.gabrieltbernardes.saga.commons.outbox;

import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava um evento na outbox. Exige uma transação aberta ({@code MANDATORY}): o evento só existe
 * se a mudança de estado que o gerou também for gravada. Quem publica no Kafka é o {@link OutboxPublisher}.
 */
@Component
public class OutboxWriter {

    private final OutboxRepository repository;
    private final EventMapper eventMapper;

    public OutboxWriter(OutboxRepository repository, EventMapper eventMapper) {
        this.repository = repository;
        this.eventMapper = eventMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(String topico, EventEnvelope evento) {
        repository.save(OutboxEvent.novo(topico, evento, eventMapper.paraJson(evento)));
    }
}
