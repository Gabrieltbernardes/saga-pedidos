package io.github.gabrieltbernardes.saga.events;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Envelope comum a todos os eventos da saga.
 *
 * <p>O {@code eventId} identifica a mensagem (usado pela idempotência); o {@code pedidoId}
 * identifica a saga e é também a chave da mensagem no Kafka, o que mantém todos os eventos
 * de um pedido na mesma partição de cada tópico.
 */
public record EventEnvelope(
        UUID eventId,
        String type,
        UUID pedidoId,
        Instant occurredAt,
        String correlationId,
        JsonNode payload) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId é obrigatório");
        Objects.requireNonNull(type, "type é obrigatório");
        Objects.requireNonNull(pedidoId, "pedidoId é obrigatório");
        Objects.requireNonNull(occurredAt, "occurredAt é obrigatório");
        Objects.requireNonNull(payload, "payload é obrigatório");
    }
}
