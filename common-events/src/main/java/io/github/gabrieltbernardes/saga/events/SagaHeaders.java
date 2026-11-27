package io.github.gabrieltbernardes.saga.events;

/** Cabeçalhos Kafka usados pela saga. */
public final class SagaHeaders {

    /** Id que acompanha o pedido pelos três serviços (também vai para o MDC dos logs). */
    public static final String CORRELATION_ID = "correlationId";

    /** Tipo do evento, para filtrar no Kafka UI sem abrir o JSON. */
    public static final String EVENT_TYPE = "eventType";

    /** Cabeçalho HTTP aceito pelo order-service para informar o correlationId. */
    public static final String HTTP_CORRELATION_ID = "X-Correlation-Id";

    private SagaHeaders() {
    }
}
