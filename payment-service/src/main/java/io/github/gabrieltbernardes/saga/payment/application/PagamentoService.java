package io.github.gabrieltbernardes.saga.payment.application;

import io.github.gabrieltbernardes.saga.commons.idempotencia.IdempotencyGuard;
import io.github.gabrieltbernardes.saga.commons.outbox.OutboxWriter;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueReservadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoAprovadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.PagamentoRecusadoPayload;
import io.github.gabrieltbernardes.saga.payment.domain.Pagamento;
import io.github.gabrieltbernardes.saga.payment.domain.Pagamentos;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class PagamentoService {

    private static final Logger log = LoggerFactory.getLogger(PagamentoService.class);

    private final Pagamentos pagamentos;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotencia;
    private final EventMapper eventMapper;
    private final MeterRegistry meterRegistry;

    public PagamentoService(Pagamentos pagamentos, OutboxWriter outbox, IdempotencyGuard idempotencia,
                            EventMapper eventMapper, MeterRegistry meterRegistry) {
        this.pagamentos = pagamentos;
        this.outbox = outbox;
        this.idempotencia = idempotencia;
        this.eventMapper = eventMapper;
        this.meterRegistry = meterRegistry;
    }

    /** EstoqueReservado → cobra e publica PagamentoAprovado ou PagamentoRecusado. */
    @Transactional
    public void processar(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        UUID pedidoId = evento.pedidoId();
        if (pagamentos.buscarPorPedido(pedidoId).isPresent()) {
            log.warn("Pedido {} já foi cobrado; EstoqueReservado repetido ignorado", pedidoId);
            return;
        }

        EstoqueReservadoPayload reserva = eventMapper.payload(evento, EstoqueReservadoPayload.class);
        Pagamento pagamento = Pagamento.processar(pedidoId, reserva.cliente(), reserva.valorTotal());
        pagamentos.salvar(pagamento);

        if (pagamento.aprovado()) {
            outbox.registrar(Topicos.PAGAMENTOS_APROVADO, eventMapper.criar(
                    TiposEvento.PAGAMENTO_APROVADO, pedidoId, evento.correlationId(),
                    new PagamentoAprovadoPayload(pagamento.id(), pagamento.valor())));
            log.info("Pagamento do pedido {} APROVADO ({})", pedidoId, pagamento.valor());
        } else {
            outbox.registrar(Topicos.PAGAMENTOS_RECUSADO, eventMapper.criar(
                    TiposEvento.PAGAMENTO_RECUSADO, pedidoId, evento.correlationId(),
                    new PagamentoRecusadoPayload(pagamento.id(), pagamento.motivoRecusa().name(), pagamento.valor())));
            log.info("Pagamento do pedido {} RECUSADO ({})", pedidoId, pagamento.motivoRecusa());
        }
        meterRegistry.counter("saga.pagamentos", "status", pagamento.status().name()).increment();
    }

    @Transactional(readOnly = true)
    public Optional<Pagamento> buscarPorPedido(UUID pedidoId) {
        return pagamentos.buscarPorPedido(pedidoId);
    }
}
