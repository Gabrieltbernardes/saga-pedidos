package io.github.gabrieltbernardes.saga.commons.testsupport;

import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;

/** Publica mensagens cruas nos tópicos e lê o que os serviços publicaram, filtrando pela chave (pedidoId). */
public final class KafkaTestSupport implements AutoCloseable {

    private final String bootstrapServers;
    private final KafkaProducer<String, String> producer;
    private final EventMapper eventMapper;

    public KafkaTestSupport(String bootstrapServers, EventMapper eventMapper) {
        this.bootstrapServers = bootstrapServers;
        this.eventMapper = eventMapper;
        this.producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    public void publicar(String topico, EventEnvelope evento) {
        var registro = new ProducerRecord<>(topico, evento.pedidoId().toString(), eventMapper.paraJson(evento));
        if (evento.correlationId() != null) {
            registro.headers().add(new RecordHeader(SagaHeaders.CORRELATION_ID,
                    evento.correlationId().getBytes(StandardCharsets.UTF_8)));
        }
        enviar(registro);
    }

    public void publicarCru(String topico, String chave, String valor) {
        enviar(new ProducerRecord<>(topico, chave, valor));
    }

    /** Espera até existirem pelo menos {@code quantidade} mensagens com a chave no tópico. */
    public List<ConsumerRecord<String, String>> aguardar(String topico, String chave, int quantidade) {
        return await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(300))
                .until(() -> lerTodas(topico, chave), lista -> lista.size() >= quantidade);
    }

    public List<EventEnvelope> aguardarEventos(String topico, UUID pedidoId, int quantidade) {
        return aguardar(topico, pedidoId.toString(), quantidade).stream()
                .map(r -> eventMapper.ler(r.value()))
                .toList();
    }

    /** Lê o tópico do início ao fim (no momento da chamada) e devolve as mensagens da chave. */
    public List<ConsumerRecord<String, String>> lerTodas(String topico, String chave) {
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {

            List<PartitionInfo> infos = consumer.partitionsFor(topico, Duration.ofSeconds(10));
            if (infos == null || infos.isEmpty()) {
                return List.of();
            }
            List<TopicPartition> particoes = infos.stream()
                    .map(p -> new TopicPartition(topico, p.partition()))
                    .toList();
            consumer.assign(particoes);
            consumer.seekToBeginning(particoes);
            Map<TopicPartition, Long> fim = consumer.endOffsets(particoes);

            List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (naoChegouAoFim(consumer, particoes, fim) && System.nanoTime() < limite) {
                for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(200))) {
                    if (chave.equals(r.key())) {
                        encontrados.add(r);
                    }
                }
            }
            return encontrados;
        }
    }

    private static boolean naoChegouAoFim(KafkaConsumer<String, String> consumer,
                                          List<TopicPartition> particoes,
                                          Map<TopicPartition, Long> fim) {
        return particoes.stream().anyMatch(tp -> consumer.position(tp) < fim.get(tp));
    }

    private void enviar(ProducerRecord<String, String> registro) {
        try {
            producer.send(registro).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao publicar no tópico " + registro.topic(), e);
        }
    }

    @Override
    public void close() {
        producer.close(Duration.ofSeconds(5));
    }
}
