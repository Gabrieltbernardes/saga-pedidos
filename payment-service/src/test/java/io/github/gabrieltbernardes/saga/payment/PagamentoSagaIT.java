package io.github.gabrieltbernardes.saga.payment;

import io.github.gabrieltbernardes.saga.commons.testsupport.KafkaTestSupport;
import io.github.gabrieltbernardes.saga.commons.testsupport.SagaContainers;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueReservadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoAprovadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoRecusadoPayload;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "saga.outbox.intervalo-ms=200",
        "saga.kafka.retry.intervalo-inicial-ms=100"
})
@ImportTestcontainers(SagaContainers.class)
class PagamentoSagaIT {

    private static final EventMapper EVENTOS = new EventMapper(EventMapper.objectMapperPadrao());
    private static KafkaTestSupport kafka;

    @BeforeAll
    static void conectar() {
        kafka = new KafkaTestSupport(SagaContainers.KAFKA.getBootstrapServers(), EVENTOS);
    }

    @AfterAll
    static void desconectar() {
        kafka.close();
    }

    @Test
    void valor_dentro_do_limite_aprova() {
        UUID pedidoId = UUID.randomUUID();

        kafka.publicar(Topicos.ESTOQUE_RESERVADO, estoqueReservado(pedidoId, "Ana", "300.00"));

        EventEnvelope evento = kafka.aguardarEventos(Topicos.PAGAMENTOS_APROVADO, pedidoId, 1).getFirst();
        assertThat(evento.type()).isEqualTo(TiposEvento.PAGAMENTO_APROVADO);
        assertThat(evento.correlationId()).isEqualTo("teste-" + pedidoId);
        assertThat(EVENTOS.payload(evento, PagamentoAprovadoPayload.class).valor()).isEqualByComparingTo("300.00");
    }

    @Test
    void valor_acima_de_mil_recusa_com_limite_excedido() {
        UUID pedidoId = UUID.randomUUID();

        kafka.publicar(Topicos.ESTOQUE_RESERVADO, estoqueReservado(pedidoId, "Ana", "1500.00"));

        EventEnvelope evento = kafka.aguardarEventos(Topicos.PAGAMENTOS_RECUSADO, pedidoId, 1).getFirst();
        assertThat(EVENTOS.payload(evento, PagamentoRecusadoPayload.class).motivo()).isEqualTo("LIMITE_EXCEDIDO");
        assertThat(kafka.lerTodas(Topicos.PAGAMENTOS_APROVADO, pedidoId.toString())).isEmpty();
    }

    @Test
    void cliente_recusar_recusa_mesmo_com_valor_baixo() {
        UUID pedidoId = UUID.randomUUID();

        kafka.publicar(Topicos.ESTOQUE_RESERVADO, estoqueReservado(pedidoId, "recusar", "10.00"));

        EventEnvelope evento = kafka.aguardarEventos(Topicos.PAGAMENTOS_RECUSADO, pedidoId, 1).getFirst();
        assertThat(EVENTOS.payload(evento, PagamentoRecusadoPayload.class).motivo()).isEqualTo("CLIENTE_RECUSADO");
    }

    @Test
    void evento_duplicado_cobra_uma_unica_vez() {
        UUID pedidoId = UUID.randomUUID();
        EventEnvelope reservado = estoqueReservado(pedidoId, "Ana", "50.00");

        kafka.publicar(Topicos.ESTOQUE_RESERVADO, reservado);
        kafka.publicar(Topicos.ESTOQUE_RESERVADO, reservado);

        kafka.aguardar(Topicos.PAGAMENTOS_APROVADO, pedidoId.toString(), 1);
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(5))
                .until(() -> kafka.lerTodas(Topicos.PAGAMENTOS_APROVADO, pedidoId.toString()).size() == 1);
    }

    @Test
    void payload_incompativel_vai_para_a_dlt() {
        UUID pedidoId = UUID.randomUUID();
        String semPayloadValido = """
                {"eventId":"%s","type":"EstoqueReservado","pedidoId":"%s","occurredAt":"2026-11-27T15:04:00Z",
                 "correlationId":"c","payload":"isto deveria ser um objeto"}
                """.formatted(UUID.randomUUID(), pedidoId);

        kafka.publicarCru(Topicos.ESTOQUE_RESERVADO, pedidoId.toString(), semPayloadValido);

        assertThat(kafka.aguardar(Topicos.dlt(Topicos.ESTOQUE_RESERVADO), pedidoId.toString(), 1)).hasSize(1);
    }

    private static EventEnvelope estoqueReservado(UUID pedidoId, String cliente, String valor) {
        var payload = new EstoqueReservadoPayload(cliente, new BigDecimal(valor),
                List.of(new ItemPayload("TECLADO-01", 1, new BigDecimal(valor))));
        return EVENTOS.criar(TiposEvento.ESTOQUE_RESERVADO, pedidoId, "teste-" + pedidoId, payload);
    }
}
