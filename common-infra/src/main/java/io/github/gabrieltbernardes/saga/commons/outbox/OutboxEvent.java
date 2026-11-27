package io.github.gabrieltbernardes.saga.commons.outbox;

import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

/** Linha da tabela {@code outbox}: um evento gravado junto com a mudança de estado, à espera de publicação. */
@Entity
@Table(name = "outbox")
public class OutboxEvent {

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(nullable = false, length = 100)
    private String topic;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected OutboxEvent() {
        // JPA
    }

    public static OutboxEvent novo(String topico, EventEnvelope evento, String json) {
        OutboxEvent e = new OutboxEvent();
        e.id = evento.eventId();
        e.aggregateId = evento.pedidoId();
        e.topic = topico;
        e.eventType = evento.type();
        e.correlationId = evento.correlationId();
        e.payload = json;
        e.createdAt = Instant.now();
        return e;
    }

    public void marcarPublicado(Instant quando) {
        this.publishedAt = quando;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getTopic() {
        return topic;
    }

    public String getEventType() {
        return eventType;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
