package io.github.gabrieltbernardes.saga.commons.idempotencia;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Consumidor idempotente: o Kafka entrega pelo menos uma vez, então o mesmo evento pode chegar de novo.
 *
 * <p>Deve ser chamado no início da transação do listener ({@code MANDATORY}). Se o {@code eventId} já
 * foi processado, devolve {@code false} e o serviço ignora o evento; senão, grava o id e devolve
 * {@code true}. Como o id e o efeito do evento são gravados na mesma transação, ou os dois ficam,
 * ou nenhum fica.
 */
@Component
public class IdempotencyGuard {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyGuard.class);

    private final ProcessedEventRepository repository;
    private final Counter duplicados;

    public IdempotencyGuard(ProcessedEventRepository repository, MeterRegistry meterRegistry) {
        this.repository = repository;
        this.duplicados = meterRegistry.counter("saga.eventos.duplicados");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean primeiraVez(UUID eventId) {
        if (repository.existsById(eventId)) {
            duplicados.increment();
            log.info("Evento {} já processado; ignorando a entrega duplicada", eventId);
            return false;
        }
        repository.save(ProcessedEvent.de(eventId));
        return true;
    }
}
