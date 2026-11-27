package io.github.gabrieltbernardes.saga.commons;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propriedades {@code saga.*}. Todos os valores têm padrão; o application.yml só sobrescreve o que precisa.
 */
@ConfigurationProperties("saga")
public record SagaProperties(@DefaultValue Kafka kafka, @DefaultValue Outbox outbox) {

    /**
     * @param particoes partições de cada tópico (e da sua DLT, que precisa ter pelo menos as mesmas)
     * @param replicas  fator de replicação; 1 no ambiente local com um único broker
     */
    public record Kafka(
            @DefaultValue("3") int particoes,
            @DefaultValue("1") int replicas,
            @DefaultValue Retry retry) {
    }

    /** Backoff exponencial do consumidor: 500 ms, 1 s, 2 s e depois DLT. */
    public record Retry(
            @DefaultValue("3") int tentativas,
            @DefaultValue("500") long intervaloInicialMs,
            @DefaultValue("2.0") double multiplicador,
            @DefaultValue("5000") long intervaloMaximoMs) {
    }

    /**
     * @param intervaloMs  intervalo entre varreduras da tabela outbox
     * @param tamanhoLote  quantos eventos publicar por varredura
     */
    public record Outbox(
            @DefaultValue("1000") long intervaloMs,
            @DefaultValue("100") int tamanhoLote) {
    }
}
