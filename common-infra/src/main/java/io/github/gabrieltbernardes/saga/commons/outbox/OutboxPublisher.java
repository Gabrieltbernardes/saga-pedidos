package io.github.gabrieltbernardes.saga.commons.outbox;

import io.github.gabrieltbernardes.saga.commons.SagaProperties;
import io.github.gabrieltbernardes.saga.commons.observability.Correlacao;
import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Lê a outbox periodicamente e publica no Kafka o que ainda não saiu.
 *
 * <p>Se o Kafka cair, o envio falha, a varredura para e os eventos continuam na tabela;
 * na próxima rodada depois que o Kafka voltar, eles saem. Um evento pode ser publicado
 * mais de uma vez (por exemplo, se a aplicação cair entre o envio e o commit): por isso os
 * consumidores são idempotentes.
 *
 * <p>Em produção, o Debezium (CDC lendo o WAL do Postgres) substitui esta varredura.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final int tamanhoLote;
    private final Counter publicados;
    private final Counter falhas;

    public OutboxPublisher(OutboxRepository repository,
                           KafkaTemplate<String, String> kafka,
                           SagaProperties propriedades,
                           MeterRegistry meterRegistry) {
        this.repository = repository;
        this.kafka = kafka;
        this.tamanhoLote = propriedades.outbox().tamanhoLote();
        this.publicados = meterRegistry.counter("saga.outbox.publicados");
        this.falhas = meterRegistry.counter("saga.outbox.falhas");
        Gauge.builder("saga.outbox.pendentes", repository, OutboxRepository::countByPublishedAtIsNull)
                .description("Eventos gravados na outbox e ainda não publicados")
                .register(meterRegistry);
    }

    @Scheduled(fixedDelayString = "${saga.outbox.intervalo-ms:1000}")
    @Transactional
    public void publicarPendentes() {
        List<OutboxEvent> pendentes = repository.buscarPendentesParaPublicar(tamanhoLote);
        for (OutboxEvent evento : pendentes) {
            Correlacao.definir(evento.getCorrelationId() != null ? evento.getCorrelationId() : "-");
            try {
                kafka.send(registro(evento)).join();
                evento.marcarPublicado(Instant.now());
                publicados.increment();
                log.debug("Publicado {} em {} (pedido {})", evento.getEventType(), evento.getTopic(), evento.getAggregateId());
            } catch (RuntimeException e) {
                // Os já enviados nesta rodada são marcados no commit; o restante fica para a próxima.
                falhas.increment();
                log.warn("Falha ao publicar {} (pedido {}); fica na outbox para nova tentativa: {}",
                        evento.getEventType(), evento.getAggregateId(), e.getMessage());
                return;
            } finally {
                Correlacao.limpar();
            }
        }
    }

    private static ProducerRecord<String, String> registro(OutboxEvent evento) {
        var registro = new ProducerRecord<>(evento.getTopic(), evento.getAggregateId().toString(), evento.getPayload());
        registro.headers().add(new RecordHeader(SagaHeaders.EVENT_TYPE, bytes(evento.getEventType())));
        if (evento.getCorrelationId() != null) {
            registro.headers().add(new RecordHeader(SagaHeaders.CORRELATION_ID, bytes(evento.getCorrelationId())));
        }
        return registro;
    }

    private static byte[] bytes(String valor) {
        return valor.getBytes(StandardCharsets.UTF_8);
    }
}
