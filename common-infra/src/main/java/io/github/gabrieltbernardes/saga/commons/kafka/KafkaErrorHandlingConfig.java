package io.github.gabrieltbernardes.saga.commons.kafka;

import io.github.gabrieltbernardes.saga.commons.SagaProperties;
import io.github.gabrieltbernardes.saga.events.ErroPermanenteException;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Retry com backoff exponencial e, esgotadas as tentativas, envio para {@code <tópico>.DLT}.
 *
 * <ul>
 *   <li>Erro transitório (banco fora do ar, conflito de versão): tenta de novo.</li>
 *   <li>Erro permanente ({@link ErroPermanenteException}: JSON inválido, pedido inexistente):
 *       vai direto para a DLT, sem retry.</li>
 * </ul>
 *
 * <p>O Spring Boot liga este {@code CommonErrorHandler} à fábrica de listeners automaticamente.
 */
@Configuration
public class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate,
                                          MeterRegistry meterRegistry,
                                          SagaProperties propriedades) {
        var dlt = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (registro, erro) -> new TopicPartition(Topicos.dlt(registro.topic()), registro.partition()));

        ConsumerRecordRecoverer recoverer = (registro, erro) -> {
            log.error("Mensagem enviada para a DLT: topico={} particao={} offset={} chave={} erro={}",
                    registro.topic(), registro.partition(), registro.offset(), registro.key(), erro.toString());
            meterRegistry.counter("saga.dlt.mensagens", "topico", registro.topic()).increment();
            dlt.accept(registro, erro);
        };

        SagaProperties.Retry retry = propriedades.kafka().retry();
        var backOff = new ExponentialBackOffWithMaxRetries(retry.tentativas());
        backOff.setInitialInterval(retry.intervaloInicialMs());
        backOff.setMultiplier(retry.multiplicador());
        backOff.setMaxInterval(retry.intervaloMaximoMs());

        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(ErroPermanenteException.class);
        return handler;
    }
}
