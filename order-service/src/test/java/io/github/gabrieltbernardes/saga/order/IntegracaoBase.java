package io.github.gabrieltbernardes.saga.order;

import io.github.gabrieltbernardes.saga.commons.testsupport.KafkaTestSupport;
import io.github.gabrieltbernardes.saga.commons.testsupport.SagaContainers;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import io.github.gabrieltbernardes.saga.order.api.dto.PedidoResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Sobe o order-service inteiro contra Kafka e Postgres reais (Testcontainers). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "saga.outbox.intervalo-ms=200",
        "saga.kafka.retry.intervalo-inicial-ms=100"
})
@ImportTestcontainers(SagaContainers.class)
public abstract class IntegracaoBase {

    protected static final EventMapper EVENTOS = new EventMapper(EventMapper.objectMapperPadrao());

    private static KafkaTestSupport kafka;

    @Autowired
    protected TestRestTemplate http;

    protected static synchronized KafkaTestSupport kafka() {
        if (kafka == null) {
            kafka = new KafkaTestSupport(SagaContainers.KAFKA.getBootstrapServers(), EVENTOS);
        }
        return kafka;
    }

    protected UUID criarPedido(String json, String correlationId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(SagaHeaders.HTTP_CORRELATION_ID, correlationId);

        ResponseEntity<PedidoResponse> resposta =
                http.postForEntity("/pedidos", new HttpEntity<>(json, headers), PedidoResponse.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(resposta.getHeaders().getLocation()).isNotNull();
        return resposta.getBody().id();
    }

    protected UUID criarPedidoSimples() {
        return criarPedido("""
                {"cliente":"Ana","itens":[{"sku":"TECLADO-01","quantidade":2,"precoUnitario":150.00}]}
                """, "teste-" + UUID.randomUUID());
    }

    protected PedidoResponse consultar(UUID id) {
        return http.getForObject("/pedidos/" + id, PedidoResponse.class);
    }

    protected static EventEnvelope evento(String tipo, UUID pedidoId, Object payload) {
        return EVENTOS.criar(tipo, pedidoId, "teste-" + pedidoId, payload);
    }
}
