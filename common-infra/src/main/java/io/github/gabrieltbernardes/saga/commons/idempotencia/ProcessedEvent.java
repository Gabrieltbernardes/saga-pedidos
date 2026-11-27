package io.github.gabrieltbernardes.saga.commons.idempotencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de um evento já processado. Implementa {@link Persistable} para que o {@code save}
 * faça INSERT direto: se dois consumidores tentarem gravar o mesmo id, a chave primária
 * rejeita o segundo e a transação dele é desfeita.
 */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent implements Persistable<UUID> {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    @Transient
    private boolean novo;

    protected ProcessedEvent() {
        // JPA
    }

    public static ProcessedEvent de(UUID eventId) {
        ProcessedEvent e = new ProcessedEvent();
        e.eventId = eventId;
        e.processedAt = Instant.now();
        e.novo = true;
        return e;
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        return novo;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
