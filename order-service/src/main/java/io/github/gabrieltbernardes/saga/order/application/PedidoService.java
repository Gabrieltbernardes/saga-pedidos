package io.github.gabrieltbernardes.saga.order.application;

import io.github.gabrieltbernardes.saga.commons.idempotencia.IdempotencyGuard;
import io.github.gabrieltbernardes.saga.commons.observability.Correlacao;
import io.github.gabrieltbernardes.saga.commons.outbox.OutboxWriter;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PedidoCriadoPayload;
import io.github.gabrieltbernardes.saga.order.domain.ItemPedido;
import io.github.gabrieltbernardes.saga.order.domain.MotivoCancelamento;
import io.github.gabrieltbernardes.saga.order.domain.Pedido;
import io.github.gabrieltbernardes.saga.order.domain.Pedidos;
import io.github.gabrieltbernardes.saga.order.domain.StatusPedido;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Casos de uso do pedido: criar, consultar e reagir aos eventos da saga.
 *
 * <p>Os eventos chegam por tópicos diferentes, e o Kafka só garante ordem dentro de uma partição
 * de um mesmo tópico. Por isso cada handler confere o status atual antes de mexer: um evento
 * atrasado (por exemplo, EstoqueReservado chegando depois de PagamentoAprovado) é ignorado em vez
 * de provocar uma transição inválida.
 */
@Service
public class PedidoService {

    private static final Logger log = LoggerFactory.getLogger(PedidoService.class);

    private final Pedidos pedidos;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotencia;
    private final EventMapper eventMapper;
    private final MeterRegistry meterRegistry;

    public PedidoService(Pedidos pedidos, OutboxWriter outbox, IdempotencyGuard idempotencia,
                         EventMapper eventMapper, MeterRegistry meterRegistry) {
        this.pedidos = pedidos;
        this.outbox = outbox;
        this.idempotencia = idempotencia;
        this.eventMapper = eventMapper;
        this.meterRegistry = meterRegistry;
    }

    /** Grava o pedido como PENDENTE e, na mesma transação, o PedidoCriado na outbox. */
    @Transactional
    public Pedido criar(String cliente, List<ItemPedido> itens) {
        Pedido pedido = Pedido.criar(cliente, itens);
        pedidos.salvar(pedido);

        var payload = new PedidoCriadoPayload(pedido.cliente(), paraPayload(pedido.itens()), pedido.valorTotal());
        outbox.registrar(Topicos.PEDIDOS_CRIADO,
                eventMapper.criar(TiposEvento.PEDIDO_CRIADO, pedido.id(), Correlacao.atual(), payload));

        meterRegistry.counter("saga.pedidos.criados").increment();
        log.info("Pedido {} criado para {} no valor de {}", pedido.id(), pedido.cliente(), pedido.valorTotal());
        return pedido;
    }

    @Transactional(readOnly = true)
    public Pedido buscar(UUID id) {
        return pedidos.buscar(id).orElseThrow(() -> new PedidoNaoEncontradoException(id));
    }

    @Transactional
    public void registrarEstoqueReservado(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        Pedido pedido = carregar(evento.pedidoId());
        if (pedido.status() != StatusPedido.PENDENTE) {
            log.info("EstoqueReservado ignorado: pedido {} já está {}", pedido.id(), pedido.status());
            return;
        }
        pedido.marcarEstoqueReservado();
        pedidos.salvar(pedido);
        log.info("Pedido {} com estoque reservado", pedido.id());
    }

    @Transactional
    public void registrarEstoqueIndisponivel(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        Pedido pedido = carregar(evento.pedidoId());
        if (pedido.status() != StatusPedido.PENDENTE) {
            log.warn("EstoqueIndisponivel ignorado: pedido {} já está {}", pedido.id(), pedido.status());
            return;
        }
        cancelar(pedido, MotivoCancelamento.SEM_ESTOQUE);
    }

    /**
     * O pagamento só acontece depois da reserva, então um PagamentoAprovado com o pedido ainda
     * PENDENTE significa que o EstoqueReservado está atrasado no outro tópico: registramos a
     * reserva e confirmamos.
     */
    @Transactional
    public void registrarPagamentoAprovado(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        Pedido pedido = carregar(evento.pedidoId());
        if (pedido.status().finalizado()) {
            log.warn("PagamentoAprovado ignorado: pedido {} já está {}", pedido.id(), pedido.status());
            return;
        }
        if (pedido.status() == StatusPedido.PENDENTE) {
            pedido.marcarEstoqueReservado();
        }
        pedido.confirmar();
        pedidos.salvar(pedido);
        meterRegistry.counter("saga.pedidos.confirmados").increment();
        log.info("Pedido {} CONFIRMADO", pedido.id());
    }

    @Transactional
    public void registrarPagamentoRecusado(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        Pedido pedido = carregar(evento.pedidoId());
        if (pedido.status().finalizado()) {
            log.warn("PagamentoRecusado ignorado: pedido {} já está {}", pedido.id(), pedido.status());
            return;
        }
        cancelar(pedido, MotivoCancelamento.PAGAMENTO_RECUSADO);
    }

    @Transactional
    public void registrarEstoqueLiberado(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        Pedido pedido = carregar(evento.pedidoId());
        pedido.registrarEstoqueLiberado();
        pedidos.salvar(pedido);
        log.info("Compensação concluída: estoque do pedido {} devolvido", pedido.id());
    }

    private void cancelar(Pedido pedido, MotivoCancelamento motivo) {
        pedido.cancelar(motivo);
        pedidos.salvar(pedido);
        meterRegistry.counter("saga.pedidos.cancelados", "motivo", motivo.name()).increment();
        log.info("Pedido {} CANCELADO ({})", pedido.id(), motivo);
    }

    private Pedido carregar(UUID id) {
        return pedidos.buscar(id).orElseThrow(() -> new PedidoNaoEncontradoException(id));
    }

    private static List<ItemPayload> paraPayload(List<ItemPedido> itens) {
        return itens.stream()
                .map(i -> new ItemPayload(i.sku(), i.quantidade(), i.precoUnitario()))
                .toList();
    }
}
