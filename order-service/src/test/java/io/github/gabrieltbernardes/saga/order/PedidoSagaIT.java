package io.github.gabrieltbernardes.saga.order;

import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.SagaHeaders;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueIndisponivelPayload;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueLiberadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueReservadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoAprovadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoRecusadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PedidoCriadoPayload;
import io.github.gabrieltbernardes.saga.order.api.dto.PedidoResponse;
import io.github.gabrieltbernardes.saga.order.domain.MotivoCancelamento;
import io.github.gabrieltbernardes.saga.order.domain.StatusPedido;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class PedidoSagaIT extends IntegracaoBase {

    private static final List<ItemPayload> ITENS = List.of(new ItemPayload("TECLADO-01", 2, new BigDecimal("150.00")));

    @Test
    void post_grava_pendente_e_publica_pedido_criado_pela_outbox_com_correlation_id() {
        UUID id = criarPedido("""
                {"cliente":"Ana","itens":[{"sku":"TECLADO-01","quantidade":2,"precoUnitario":150.00},
                                          {"sku":"MOUSE-01","quantidade":1,"precoUnitario":80.50}]}
                """, "req-123");

        assertThat(consultar(id).status()).isEqualTo(StatusPedido.PENDENTE);

        ConsumerRecord<String, String> registro = kafka().aguardar(Topicos.PEDIDOS_CRIADO, id.toString(), 1).getFirst();
        EventEnvelope evento = EVENTOS.ler(registro.value());
        PedidoCriadoPayload payload = EVENTOS.payload(evento, PedidoCriadoPayload.class);

        assertThat(evento.type()).isEqualTo(TiposEvento.PEDIDO_CRIADO);
        assertThat(evento.correlationId()).isEqualTo("req-123");
        assertThat(new String(registro.headers().lastHeader(SagaHeaders.CORRELATION_ID).value(), StandardCharsets.UTF_8))
                .isEqualTo("req-123");
        assertThat(payload.cliente()).isEqualTo("Ana");
        assertThat(payload.valorTotal()).isEqualByComparingTo("380.50");
        assertThat(payload.itens()).hasSize(2);
    }

    @Test
    void caminho_feliz_estoque_reservado_e_pagamento_aprovado_confirmam_o_pedido() {
        UUID id = criarPedidoSimples();

        kafka().publicar(Topicos.ESTOQUE_RESERVADO, evento(TiposEvento.ESTOQUE_RESERVADO, id,
                new EstoqueReservadoPayload("Ana", new BigDecimal("300.00"), ITENS)));
        aguardarStatus(id, StatusPedido.ESTOQUE_RESERVADO);

        kafka().publicar(Topicos.PAGAMENTOS_APROVADO, evento(TiposEvento.PAGAMENTO_APROVADO, id,
                new PagamentoAprovadoPayload(UUID.randomUUID(), new BigDecimal("300.00"))));
        PedidoResponse pedido = aguardarStatus(id, StatusPedido.CONFIRMADO);

        assertThat(pedido.motivoCancelamento()).isNull();
    }

    @Test
    void pagamento_aprovado_que_chega_antes_da_reserva_tambem_confirma() {
        UUID id = criarPedidoSimples();

        kafka().publicar(Topicos.PAGAMENTOS_APROVADO, evento(TiposEvento.PAGAMENTO_APROVADO, id,
                new PagamentoAprovadoPayload(UUID.randomUUID(), new BigDecimal("300.00"))));
        aguardarStatus(id, StatusPedido.CONFIRMADO);

        // A reserva atrasada é ignorada em vez de gerar transição inválida (e ir para a DLT)
        kafka().publicar(Topicos.ESTOQUE_RESERVADO, evento(TiposEvento.ESTOQUE_RESERVADO, id,
                new EstoqueReservadoPayload("Ana", new BigDecimal("300.00"), ITENS)));
        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(4))
                .until(() -> consultar(id).status() == StatusPedido.CONFIRMADO);
        assertThat(kafka().lerTodas(Topicos.dlt(Topicos.ESTOQUE_RESERVADO), id.toString())).isEmpty();
    }

    @Test
    void falta_de_estoque_cancela_com_motivo_sem_estoque() {
        UUID id = criarPedidoSimples();

        kafka().publicar(Topicos.ESTOQUE_INDISPONIVEL, evento(TiposEvento.ESTOQUE_INDISPONIVEL, id,
                new EstoqueIndisponivelPayload("SEM_ESTOQUE", List.of("TECLADO-01"))));
        PedidoResponse pedido = aguardarStatus(id, StatusPedido.CANCELADO);

        assertThat(pedido.motivoCancelamento()).isEqualTo(MotivoCancelamento.SEM_ESTOQUE);
    }

    @Test
    void pagamento_recusado_cancela_e_estoque_liberado_marca_a_compensacao() {
        UUID id = criarPedidoSimples();
        kafka().publicar(Topicos.ESTOQUE_RESERVADO, evento(TiposEvento.ESTOQUE_RESERVADO, id,
                new EstoqueReservadoPayload("Ana", new BigDecimal("300.00"), ITENS)));
        aguardarStatus(id, StatusPedido.ESTOQUE_RESERVADO);

        kafka().publicar(Topicos.PAGAMENTOS_RECUSADO, evento(TiposEvento.PAGAMENTO_RECUSADO, id,
                new PagamentoRecusadoPayload(UUID.randomUUID(), "LIMITE_EXCEDIDO", new BigDecimal("300.00"))));
        kafka().publicar(Topicos.ESTOQUE_LIBERADO, evento(TiposEvento.ESTOQUE_LIBERADO, id,
                new EstoqueLiberadoPayload(ITENS)));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            PedidoResponse pedido = consultar(id);
            assertThat(pedido.status()).isEqualTo(StatusPedido.CANCELADO);
            assertThat(pedido.motivoCancelamento()).isEqualTo(MotivoCancelamento.PAGAMENTO_RECUSADO);
            assertThat(pedido.estoqueLiberado()).isTrue();
        });
    }

    @Test
    void json_invalido_vai_para_a_dlt() {
        String chave = UUID.randomUUID().toString();

        kafka().publicarCru(Topicos.ESTOQUE_RESERVADO, chave, "{isto não é json");

        var naDlt = kafka().aguardar(Topicos.dlt(Topicos.ESTOQUE_RESERVADO), chave, 1);
        assertThat(naDlt.getFirst().value()).isEqualTo("{isto não é json");
    }

    @Test
    void evento_de_pedido_inexistente_vai_para_a_dlt() {
        UUID inexistente = UUID.randomUUID();

        kafka().publicar(Topicos.PAGAMENTOS_APROVADO, evento(TiposEvento.PAGAMENTO_APROVADO, inexistente,
                new PagamentoAprovadoPayload(UUID.randomUUID(), BigDecimal.TEN)));

        assertThat(kafka().aguardar(Topicos.dlt(Topicos.PAGAMENTOS_APROVADO), inexistente.toString(), 1)).hasSize(1);
    }

    @Test
    void requisicao_invalida_devolve_400_com_campos() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<String> resposta = http.postForEntity("/pedidos",
                new HttpEntity<>("{\"cliente\":\"\",\"itens\":[]}", headers), String.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resposta.getBody()).contains("\"cliente\"", "\"itens\"");
    }

    @Test
    void pedido_inexistente_devolve_404() {
        ResponseEntity<String> resposta = http.getForEntity("/pedidos/" + UUID.randomUUID(), String.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private PedidoResponse aguardarStatus(UUID id, StatusPedido esperado) {
        return await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(200))
                .until(() -> consultar(id), p -> p.status() == esperado);
    }
}
