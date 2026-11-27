package io.github.gabrieltbernardes.saga.events;

import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoRecusadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PedidoCriadoPayload;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventMapperTest {

    private static final Instant AGORA = Instant.parse("2026-11-27T15:04:00Z");

    private final EventMapper mapper = new EventMapper(
            EventMapper.objectMapperPadrao(), Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void ida_e_volta_preserva_envelope_e_payload() {
        UUID pedidoId = UUID.randomUUID();
        var payload = new PedidoCriadoPayload("Ana",
                List.of(new ItemPayload("TECLADO-01", 2, new BigDecimal("150.00"))), new BigDecimal("300.00"));

        EventEnvelope original = mapper.criar(TiposEvento.PEDIDO_CRIADO, pedidoId, "req-123", payload);
        String json = mapper.paraJson(original);
        EventEnvelope lido = mapper.ler(json);

        assertThat(json).contains("\"occurredAt\":\"2026-11-27T15:04:00Z\"");
        assertThat(lido).isEqualTo(original);
        assertThat(mapper.payload(lido, PedidoCriadoPayload.class)).isEqualTo(payload);
    }

    @Test
    void segue_o_formato_do_envelope_documentado() {
        var payload = new PagamentoRecusadoPayload(UUID.randomUUID(), "LIMITE_EXCEDIDO", new BigDecimal("1500.00"));
        String json = mapper.paraJson(mapper.criar(TiposEvento.PAGAMENTO_RECUSADO, UUID.randomUUID(), "req-123", payload));

        assertThat(json)
                .contains("\"eventId\"", "\"type\":\"PagamentoRecusado\"", "\"pedidoId\"",
                        "\"occurredAt\"", "\"correlationId\":\"req-123\"", "\"motivo\":\"LIMITE_EXCEDIDO\"");
    }

    @Test
    void json_malformado_vira_erro_permanente() {
        assertThatThrownBy(() -> mapper.ler("{nao-e-json"))
                .isInstanceOf(EventoInvalidoException.class)
                .isInstanceOf(ErroPermanenteException.class);
    }

    @Test
    void envelope_sem_campo_obrigatorio_vira_erro_permanente() {
        String semPedidoId = """
                {"eventId":"%s","type":"PedidoCriado","occurredAt":"2026-11-27T15:04:00Z","payload":{}}
                """.formatted(UUID.randomUUID());

        assertThatThrownBy(() -> mapper.ler(semPedidoId)).isInstanceOf(EventoInvalidoException.class);
    }

    @Test
    void mensagem_vazia_vira_erro_permanente() {
        assertThatThrownBy(() -> mapper.ler("  ")).isInstanceOf(EventoInvalidoException.class);
    }

    @Test
    void campos_desconhecidos_sao_ignorados_para_permitir_evolucao_do_contrato() {
        String json = """
                {"eventId":"%s","type":"PedidoCriado","pedidoId":"%s","occurredAt":"2026-11-27T15:04:00Z",
                 "correlationId":"c","payload":{"cliente":"Ana","itens":[],"valorTotal":10,"campoNovo":true},
                 "versao":2}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        EventEnvelope envelope = mapper.ler(json);

        assertThat(mapper.payload(envelope, PedidoCriadoPayload.class).cliente()).isEqualTo("Ana");
    }
}
