package io.github.gabrieltbernardes.saga.inventory;

import io.github.gabrieltbernardes.saga.commons.testsupport.KafkaTestSupport;
import io.github.gabrieltbernardes.saga.commons.testsupport.SagaContainers;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueIndisponivelPayload;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueReservadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoRecusadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PedidoCriadoPayload;
import io.github.gabrieltbernardes.saga.inventory.api.EstoqueController.ProdutoResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "saga.outbox.intervalo-ms=200",
        "saga.kafka.retry.intervalo-inicial-ms=100"
})
@ImportTestcontainers(SagaContainers.class)
class EstoqueSagaIT {

    private static final EventMapper EVENTOS = new EventMapper(EventMapper.objectMapperPadrao());
    private static KafkaTestSupport kafka;

    @Autowired
    private TestRestTemplate http;

    @BeforeAll
    static void conectar() {
        kafka = new KafkaTestSupport(SagaContainers.KAFKA.getBootstrapServers(), EVENTOS);
    }

    @AfterAll
    static void desconectar() {
        kafka.close();
    }

    @Test
    void pedido_criado_reserva_o_estoque_e_publica_estoque_reservado() {
        int antes = disponivel("TECLADO-01");
        UUID pedidoId = UUID.randomUUID();

        kafka.publicar(Topicos.PEDIDOS_CRIADO, pedidoCriado(pedidoId, "Ana", "TECLADO-01", 2, "150.00"));

        EventEnvelope evento = kafka.aguardarEventos(Topicos.ESTOQUE_RESERVADO, pedidoId, 1).getFirst();
        EstoqueReservadoPayload payload = EVENTOS.payload(evento, EstoqueReservadoPayload.class);
        assertThat(evento.type()).isEqualTo(TiposEvento.ESTOQUE_RESERVADO);
        assertThat(evento.correlationId()).isEqualTo("teste-" + pedidoId);
        assertThat(payload.cliente()).isEqualTo("Ana");
        assertThat(payload.valorTotal()).isEqualByComparingTo("300.00");
        assertThat(disponivel("TECLADO-01")).isEqualTo(antes - 2);
    }

    @Test
    void sem_estoque_publica_estoque_indisponivel_e_nao_mexe_no_estoque() {
        int teclados = disponivel("TECLADO-01");
        UUID pedidoId = UUID.randomUUID();
        var payload = new PedidoCriadoPayload("Ana", List.of(
                new ItemPayload("TECLADO-01", 1, new BigDecimal("150.00")),
                new ItemPayload("CADEIRA-01", 1, new BigDecimal("900.00"))), new BigDecimal("1050.00"));

        kafka.publicar(Topicos.PEDIDOS_CRIADO, EVENTOS.criar(TiposEvento.PEDIDO_CRIADO, pedidoId, "c", payload));

        EventEnvelope evento = kafka.aguardarEventos(Topicos.ESTOQUE_INDISPONIVEL, pedidoId, 1).getFirst();
        assertThat(EVENTOS.payload(evento, EstoqueIndisponivelPayload.class).skusIndisponiveis())
                .containsExactly("CADEIRA-01");
        assertThat(disponivel("TECLADO-01")).isEqualTo(teclados);
        assertThat(kafka.lerTodas(Topicos.ESTOQUE_RESERVADO, pedidoId.toString())).isEmpty();
    }

    /** O teste de idempotência pedido no roteiro: o mesmo PagamentoRecusado duas vezes, estoque devolvido uma vez. */
    @Test
    void pagamento_recusado_duplicado_devolve_o_estoque_uma_unica_vez() {
        int antes = disponivel("MONITOR-01");
        UUID pedidoId = UUID.randomUUID();
        kafka.publicar(Topicos.PEDIDOS_CRIADO, pedidoCriado(pedidoId, "recusar", "MONITOR-01", 3, "1200.00"));
        kafka.aguardar(Topicos.ESTOQUE_RESERVADO, pedidoId.toString(), 1);
        assertThat(disponivel("MONITOR-01")).isEqualTo(antes - 3);

        EventEnvelope recusado = EVENTOS.criar(TiposEvento.PAGAMENTO_RECUSADO, pedidoId, "c",
                new PagamentoRecusadoPayload(UUID.randomUUID(), "LIMITE_EXCEDIDO", new BigDecimal("3600.00")));
        kafka.publicar(Topicos.PAGAMENTOS_RECUSADO, recusado);
        kafka.publicar(Topicos.PAGAMENTOS_RECUSADO, recusado);

        kafka.aguardar(Topicos.ESTOQUE_LIBERADO, pedidoId.toString(), 1);
        // Dá tempo de a segunda entrega ser consumida (e ignorada)
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(5))
                .until(() -> disponivel("MONITOR-01") == antes);
        assertThat(kafka.lerTodas(Topicos.ESTOQUE_LIBERADO, pedidoId.toString())).hasSize(1);
    }

    @Test
    void pedido_criado_duplicado_reserva_uma_unica_vez() {
        int antes = disponivel("NOTEBOOK-01");
        UUID pedidoId = UUID.randomUUID();
        EventEnvelope criado = pedidoCriado(pedidoId, "Ana", "NOTEBOOK-01", 1, "5000.00");

        kafka.publicar(Topicos.PEDIDOS_CRIADO, criado);
        kafka.publicar(Topicos.PEDIDOS_CRIADO, criado);

        kafka.aguardar(Topicos.ESTOQUE_RESERVADO, pedidoId.toString(), 1);
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(5))
                .until(() -> disponivel("NOTEBOOK-01") == antes - 1);
        assertThat(kafka.lerTodas(Topicos.ESTOQUE_RESERVADO, pedidoId.toString())).hasSize(1);
    }

    @Test
    void pagamento_recusado_sem_reserva_vai_direto_para_a_dlt() {
        UUID semReserva = UUID.randomUUID();

        kafka.publicar(Topicos.PAGAMENTOS_RECUSADO, EVENTOS.criar(TiposEvento.PAGAMENTO_RECUSADO, semReserva, "c",
                new PagamentoRecusadoPayload(UUID.randomUUID(), "LIMITE_EXCEDIDO", BigDecimal.TEN)));

        var naDlt = kafka.aguardar(Topicos.dlt(Topicos.PAGAMENTOS_RECUSADO), semReserva.toString(), 1);
        assertThat(naDlt).hasSize(1);
        assertThat(kafka.lerTodas(Topicos.ESTOQUE_LIBERADO, semReserva.toString())).isEmpty();
    }

    @Test
    void json_invalido_vai_para_a_dlt() {
        String chave = UUID.randomUUID().toString();

        kafka.publicarCru(Topicos.PEDIDOS_CRIADO, chave, "não é json");

        assertThat(kafka.aguardar(Topicos.dlt(Topicos.PEDIDOS_CRIADO), chave, 1)).hasSize(1);
    }

    private int disponivel(String sku) {
        return http.getForObject("/estoque/" + sku, ProdutoResponse.class).quantidadeDisponivel();
    }

    private static EventEnvelope pedidoCriado(UUID pedidoId, String cliente, String sku, int quantidade, String preco) {
        BigDecimal precoUnitario = new BigDecimal(preco);
        var payload = new PedidoCriadoPayload(cliente,
                List.of(new ItemPayload(sku, quantidade, precoUnitario)),
                precoUnitario.multiply(BigDecimal.valueOf(quantidade)));
        return EVENTOS.criar(TiposEvento.PEDIDO_CRIADO, pedidoId, "teste-" + pedidoId, payload);
    }
}
