package io.github.gabrieltbernardes.saga.events;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Cria, serializa e lê envelopes. Toda falha de leitura vira {@link EventoInvalidoException},
 * que é um erro permanente: a mensagem vai direto para a DLT.
 */
public class EventMapper {

    private final ObjectMapper objectMapper;
    private final Clock clock;

    public EventMapper(ObjectMapper objectMapper) {
        this(objectMapper, Clock.systemUTC());
    }

    /**
     * Trabalha numa cópia do ObjectMapper recebido, ajustada para valores monetários:
     * BigDecimal sem notação científica ({@code 150.00}, não {@code 1.5E+2}) e decimais
     * lidos como BigDecimal, nunca como double.
     */
    public EventMapper(ObjectMapper objectMapper, Clock clock) {
        this.objectMapper = Objects.requireNonNull(objectMapper).copy()
                .configure(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false)
                .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN);
        this.clock = Objects.requireNonNull(clock);
    }

    /** ObjectMapper com datas ISO-8601 e tolerante a campos novos, para uso fora do Spring (testes, e2e). */
    public static ObjectMapper objectMapperPadrao() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public EventEnvelope criar(String tipo, UUID pedidoId, String correlationId, Object payload) {
        return new EventEnvelope(
                UUID.randomUUID(),
                tipo,
                pedidoId,
                Instant.now(clock),
                correlationId,
                objectMapper.valueToTree(payload));
    }

    public String paraJson(EventEnvelope envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar o evento " + envelope.eventId(), e);
        }
    }

    public EventEnvelope ler(String json) {
        if (json == null || json.isBlank()) {
            throw new EventoInvalidoException("Mensagem vazia", null);
        }
        try {
            return objectMapper.readValue(json, EventEnvelope.class);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new EventoInvalidoException("Mensagem não é um envelope válido: " + e.getMessage(), e);
        }
    }

    public <T> T payload(EventEnvelope envelope, Class<T> tipo) {
        try {
            T valor = objectMapper.treeToValue(envelope.payload(), tipo);
            if (valor == null) {
                throw new EventoInvalidoException("Payload vazio no evento " + envelope.eventId(), null);
            }
            return valor;
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new EventoInvalidoException(
                    "Payload do evento " + envelope.eventId() + " não é um " + tipo.getSimpleName(), e);
        }
    }
}
