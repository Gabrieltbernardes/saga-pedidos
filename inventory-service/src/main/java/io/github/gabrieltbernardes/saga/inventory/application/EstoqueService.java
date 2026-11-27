package io.github.gabrieltbernardes.saga.inventory.application;

import io.github.gabrieltbernardes.saga.commons.idempotencia.IdempotencyGuard;
import io.github.gabrieltbernardes.saga.commons.outbox.OutboxWriter;
import io.github.gabrieltbernardes.saga.events.EventEnvelope;
import io.github.gabrieltbernardes.saga.events.EventMapper;
import io.github.gabrieltbernardes.saga.events.TiposEvento;
import io.github.gabrieltbernardes.saga.events.Topicos;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueIndisponivelPayload;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueLiberadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.EstoqueReservadoPayload;
import io.github.gabrieltbernardes.saga.events.payload.ItemPayload;
import io.github.gabrieltbernardes.saga.events.payload.PedidoCriadoPayload;
import io.github.gabrieltbernardes.saga.inventory.domain.ItemReservado;
import io.github.gabrieltbernardes.saga.inventory.domain.Produto;
import io.github.gabrieltbernardes.saga.inventory.domain.Produtos;
import io.github.gabrieltbernardes.saga.inventory.domain.Reserva;
import io.github.gabrieltbernardes.saga.inventory.domain.ReservaDeEstoque;
import io.github.gabrieltbernardes.saga.inventory.domain.Reservas;
import io.github.gabrieltbernardes.saga.inventory.domain.StatusReserva;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class EstoqueService {

    private static final Logger log = LoggerFactory.getLogger(EstoqueService.class);

    private final Produtos produtos;
    private final Reservas reservas;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotencia;
    private final EventMapper eventMapper;
    private final MeterRegistry meterRegistry;

    public EstoqueService(Produtos produtos, Reservas reservas, OutboxWriter outbox, IdempotencyGuard idempotencia,
                          EventMapper eventMapper, MeterRegistry meterRegistry) {
        this.produtos = produtos;
        this.reservas = reservas;
        this.outbox = outbox;
        this.idempotencia = idempotencia;
        this.eventMapper = eventMapper;
        this.meterRegistry = meterRegistry;
    }

    /** PedidoCriado → reserva tudo ou nada e publica EstoqueReservado ou EstoqueIndisponivel. */
    @Transactional
    public void reservarParaPedido(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        UUID pedidoId = evento.pedidoId();
        if (reservas.buscarPorPedido(pedidoId).isPresent()) {
            log.warn("Pedido {} já tem reserva; PedidoCriado repetido com outro eventId ignorado", pedidoId);
            return;
        }

        PedidoCriadoPayload pedido = eventMapper.payload(evento, PedidoCriadoPayload.class);
        List<ItemReservado> solicitados = pedido.itens().stream()
                .map(i -> new ItemReservado(i.sku(), i.quantidade()))
                .toList();
        Map<String, Produto> encontrados = produtos.buscarParaAtualizar(
                solicitados.stream().map(ItemReservado::sku).distinct().toList());

        switch (ReservaDeEstoque.reservar(pedidoId, solicitados, encontrados)) {
            case ReservaDeEstoque.Reservado(Reserva reserva) -> {
                produtos.salvar(encontrados.values());
                reservas.salvar(reserva);
                outbox.registrar(Topicos.ESTOQUE_RESERVADO, eventMapper.criar(
                        TiposEvento.ESTOQUE_RESERVADO, pedidoId, evento.correlationId(),
                        new EstoqueReservadoPayload(pedido.cliente(), pedido.valorTotal(), pedido.itens())));
                meterRegistry.counter("saga.estoque.reservas", "resultado", "reservado").increment();
                log.info("Estoque reservado para o pedido {}", pedidoId);
            }
            case ReservaDeEstoque.Indisponivel(List<String> skus) -> {
                outbox.registrar(Topicos.ESTOQUE_INDISPONIVEL, eventMapper.criar(
                        TiposEvento.ESTOQUE_INDISPONIVEL, pedidoId, evento.correlationId(),
                        new EstoqueIndisponivelPayload("SEM_ESTOQUE", skus)));
                meterRegistry.counter("saga.estoque.reservas", "resultado", "indisponivel").increment();
                log.info("Estoque indisponível para o pedido {}: {}", pedidoId, skus);
            }
        }
    }

    /** PagamentoRecusado → compensação: devolve a reserva e publica EstoqueLiberado. */
    @Transactional
    public void liberarReserva(EventEnvelope evento) {
        if (!idempotencia.primeiraVez(evento.eventId())) {
            return;
        }
        UUID pedidoId = evento.pedidoId();
        Reserva reserva = reservas.buscarPorPedido(pedidoId)
                .orElseThrow(() -> new ReservaNaoEncontradaException(pedidoId));
        if (reserva.status() == StatusReserva.LIBERADA) {
            log.warn("Reserva do pedido {} já estava liberada; nada a devolver", pedidoId);
            return;
        }

        Map<String, Produto> afetados = produtos.buscarParaAtualizar(
                reserva.itens().stream().map(ItemReservado::sku).toList());
        reserva.liberar(afetados);
        produtos.salvar(afetados.values());
        reservas.salvar(reserva);

        List<ItemPayload> itens = reserva.itens().stream()
                .map(i -> new ItemPayload(i.sku(), i.quantidade(), null))
                .toList();
        outbox.registrar(Topicos.ESTOQUE_LIBERADO, eventMapper.criar(
                TiposEvento.ESTOQUE_LIBERADO, pedidoId, evento.correlationId(), new EstoqueLiberadoPayload(itens)));
        meterRegistry.counter("saga.estoque.compensacoes").increment();
        log.info("Compensação: reserva do pedido {} devolvida ao estoque", pedidoId);
    }

    @Transactional(readOnly = true)
    public Produto consultar(String sku) {
        return produtos.buscar(sku).orElseThrow(() -> new ProdutoNaoEncontradoException(sku));
    }

    @Transactional(readOnly = true)
    public List<Produto> listar() {
        return produtos.listar();
    }
}
