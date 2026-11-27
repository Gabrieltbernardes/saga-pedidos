package io.github.gabrieltbernardes.saga.order;

import io.github.gabrieltbernardes.saga.commons.outbox.OutboxEvent;
import io.github.gabrieltbernardes.saga.commons.outbox.OutboxRepository;
import io.github.gabrieltbernardes.saga.commons.testsupport.SagaContainers;
import io.github.gabrieltbernardes.saga.events.Topicos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * "E se o Kafka cair?" — o pedido é aceito mesmo assim, o evento espera na outbox e sai
 * sozinho quando o broker volta.
 */
class OutboxResilienciaIT extends IntegracaoBase {

    @Autowired
    private OutboxRepository outbox;

    @Test
    void evento_fica_na_outbox_com_o_kafka_fora_e_e_publicado_quando_ele_volta() {
        UUID id;
        SagaContainers.pausarKafka();
        try {
            id = criarPedidoSimples();

            // Vários ciclos da varredura se passam e o evento continua pendente
            await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(6))
                    .until(() -> pendente(id));
        } finally {
            SagaContainers.retomarKafka();
        }

        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
                .until(() -> !pendente(id));
        assertThat(kafka().aguardarEventos(Topicos.PEDIDOS_CRIADO, id, 1)).hasSize(1);
    }

    private boolean pendente(UUID pedidoId) {
        List<OutboxEvent> eventos = outbox.findByAggregateIdOrderByCreatedAt(pedidoId);
        return !eventos.isEmpty() && eventos.getFirst().getPublishedAt() == null;
    }
}
