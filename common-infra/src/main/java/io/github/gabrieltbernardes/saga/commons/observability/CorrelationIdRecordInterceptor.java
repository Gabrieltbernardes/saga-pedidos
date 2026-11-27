package io.github.gabrieltbernardes.saga.commons.observability;

import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.listener.RecordInterceptor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Antes de cada mensagem consumida, copia o cabeçalho {@code correlationId} para o MDC;
 * depois, limpa. O Spring Boot registra este bean na fábrica de listeners automaticamente.
 */
@Component
public class CorrelationIdRecordInterceptor implements RecordInterceptor<Object, Object> {

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> registro,
                                                    Consumer<Object, Object> consumer) {
        Header header = registro.headers().lastHeader(SagaHeaders.CORRELATION_ID);
        if (header != null && header.value() != null) {
            String valor = new String(header.value(), StandardCharsets.UTF_8);
            if (Correlacao.valido(valor)) {
                Correlacao.definir(valor);
            }
        }
        return registro;
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> registro, Consumer<Object, Object> consumer) {
        Correlacao.limpar();
    }
}
