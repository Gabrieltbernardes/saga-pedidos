# saga-pedidos

![CI](https://github.com/Gabrieltbernardes/saga-pedidos/actions/workflows/ci.yml/badge.svg)

Três microsserviços Spring Boot que processam um pedido usando o **padrão Saga por coreografia**,
conversando **apenas por eventos no Kafka** (nenhum serviço chama outro por HTTP).

O foco do projeto são as peças que tornam uma arquitetura orientada a eventos confiável:

- **Outbox pattern**: o evento nunca se perde, mesmo que a aplicação caia entre gravar no banco e publicar no Kafka.
- **Consumidor idempotente**: o Kafka entrega pelo menos uma vez; a mesma mensagem processada duas vezes não tem efeito duplicado.
- **Retry com backoff e Dead Letter Topic**: erro transitório tenta de novo; erro permanente vai direto para a DLT.
- **Compensação**: se o pagamento é recusado, o estoque reservado é devolvido.

| Serviço | Responsabilidade | Banco | Porta |
| --- | --- | --- | --- |
| `order-service` | Recebe o pedido via REST, guarda o status e expõe a consulta | `orders_db` | 8081 |
| `inventory-service` | Reserva e devolve o estoque | `inventory_db` | 8082 |
| `payment-service` | Simula a cobrança (aprova ou recusa) | `payment_db` | 8083 |

Stack: Java 21, Spring Boot 3.5, Spring Kafka, Spring Data JPA, Flyway, PostgreSQL 16,
Kafka 3.9 (KRaft, sem Zookeeper), Testcontainers, Awaitility, Micrometer, Docker Compose e GitHub Actions.

## Como rodar

Pré-requisito: Docker.

```bash
docker compose up --build
```

Sobem o Kafka, o Postgres (com um banco e um usuário por serviço), o [Kafka UI](http://localhost:8080)
e os três serviços. Na primeira vez o build demora alguns minutos.

### Pedido confirmado (caminho feliz)

```bash
curl -i -X POST http://localhost:8081/pedidos \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-feliz-1" \
  -d '{"cliente":"Ana","itens":[{"sku":"TECLADO-01","quantidade":2,"precoUnitario":150.00}]}'
```

A resposta é `202 Accepted` com o pedido `PENDENTE` e o cabeçalho `Location`. Um instante depois:

```bash
curl http://localhost:8081/pedidos/<id>
# "status": "CONFIRMADO"
```

### Pagamento recusado (dispara a compensação)

O pagamento recusa quando o valor passa de R$ 1.000 **ou** quando o cliente se chama `recusar`:

```bash
curl -i -X POST http://localhost:8081/pedidos \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-compensacao-1" \
  -d '{"cliente":"Ana","itens":[{"sku":"MONITOR-01","quantidade":1,"precoUnitario":1500.00}]}'
```

```bash
curl http://localhost:8081/pedidos/<id>
# "status": "CANCELADO", "motivoCancelamento": "PAGAMENTO_RECUSADO", "estoqueLiberado": true

curl http://localhost:8082/estoque/MONITOR-01
# a quantidade voltou ao valor de antes do pedido
```

Para o fluxo **sem estoque**, use o SKU `CADEIRA-01` (começa zerado): o pedido termina
`CANCELADO` com `SEM_ESTOQUE`.

### Seguindo um pedido pelos três serviços

O `X-Correlation-Id` vai no envelope de cada evento, no cabeçalho Kafka `correlationId` e no MDC dos logs:

```bash
docker compose logs order-service inventory-service payment-service | grep demo-compensacao-1
```

No Kafka UI ([localhost:8080](http://localhost:8080)) dá para ver as mensagens de cada tópico,
filtrar pela chave (o `pedidoId`) e inspecionar as DLTs.

## Fluxos

### Caminho feliz

```mermaid
sequenceDiagram
    autonumber
    actor Cliente
    participant O as order-service
    participant K as Kafka
    participant E as inventory-service
    participant P as payment-service

    Cliente->>O: POST /pedidos
    O->>O: grava PENDENTE + PedidoCriado na outbox (mesma transação)
    O-->>Cliente: 202 Accepted
    O->>K: pedidos.criado (publicado pela outbox)
    K->>E: PedidoCriado
    E->>E: reserva o estoque (tudo ou nada)
    E->>K: estoque.reservado
    K->>O: EstoqueReservado → ESTOQUE_RESERVADO
    K->>P: EstoqueReservado
    P->>P: valor ≤ R$ 1.000 → aprova
    P->>K: pagamentos.aprovado
    K->>O: PagamentoAprovado → CONFIRMADO
```

### Pagamento recusado (compensação)

```mermaid
sequenceDiagram
    autonumber
    participant O as order-service
    participant K as Kafka
    participant E as inventory-service
    participant P as payment-service

    O->>K: pedidos.criado
    K->>E: PedidoCriado
    E->>K: estoque.reservado
    K->>P: EstoqueReservado
    P->>P: valor > R$ 1.000 → recusa
    P->>K: pagamentos.recusado
    par
        K->>O: PagamentoRecusado → CANCELADO (PAGAMENTO_RECUSADO)
    and compensação
        K->>E: PagamentoRecusado
        E->>E: devolve a reserva ao estoque
        E->>K: estoque.liberado
        K->>O: EstoqueLiberado → estoqueLiberado = true
    end
```

### Sem estoque

```mermaid
sequenceDiagram
    participant O as order-service
    participant K as Kafka
    participant E as inventory-service

    O->>K: pedidos.criado
    K->>E: PedidoCriado
    E->>E: falta algum item → nada é reservado
    E->>K: estoque.indisponivel
    K->>O: EstoqueIndisponivel → CANCELADO (SEM_ESTOQUE)
```

### Estados do pedido

```mermaid
stateDiagram-v2
    [*] --> PENDENTE
    PENDENTE --> ESTOQUE_RESERVADO: EstoqueReservado
    PENDENTE --> CANCELADO: EstoqueIndisponivel / PagamentoRecusado
    ESTOQUE_RESERVADO --> CONFIRMADO: PagamentoAprovado
    ESTOQUE_RESERVADO --> CANCELADO: PagamentoRecusado
    CONFIRMADO --> [*]
    CANCELADO --> [*]
```

A máquina de estados fica no domínio (`StatusPedido`) e rejeita transições inválidas,
como `CONFIRMADO → CANCELADO`.

## Tópicos e eventos

| Tópico | Publicado por | Escutado por |
| --- | --- | --- |
| `pedidos.criado` | pedido | estoque |
| `estoque.reservado` | estoque | pedido, pagamento |
| `estoque.indisponivel` | estoque | pedido |
| `pagamentos.aprovado` | pagamento | pedido |
| `pagamentos.recusado` | pagamento | pedido, estoque |
| `estoque.liberado` | estoque | pedido |

Cada tópico tem a sua DLT (`<tópico>.DLT`). A chave da mensagem é o `pedidoId`, então todos os
eventos de um pedido caem na mesma partição de cada tópico e chegam em ordem. Todo evento usa o mesmo envelope:

```json
{
  "eventId": "6f1c2a4e-...",
  "type": "PagamentoRecusado",
  "pedidoId": "a9b2c7d1-...",
  "occurredAt": "2026-11-27T15:04:00Z",
  "correlationId": "req-123",
  "payload": { "pagamentoId": "...", "motivo": "LIMITE_EXCEDIDO", "valor": 1500.00 }
}
```

## Decisões e trade-offs

Os detalhes de cada decisão estão em [`docs/adr`](docs/adr). Resumo:

**Por que coreografia?** Cada serviço escuta um evento, faz a sua parte e publica o próximo; não existe
um coordenador. Para três passos é o desenho mais simples e mantém os serviços desacoplados. O custo é
que o fluxo fica espalhado: para entender a saga é preciso olhar os três serviços (por isso os diagramas
acima e o `correlationId`). Com mais passos ou regras condicionais, a orquestração passa a valer a pena
([ADR 0001](docs/adr/0001-coreografia-em-vez-de-orquestracao.md)).

**Por que outbox?** Gravar no banco e publicar no Kafka são duas operações sem transação comum.
Se a aplicação cair entre as duas, o pedido existe e o evento nunca sai. Com a outbox, o evento é gravado
na mesma transação da mudança de estado e um agendador publica depois
([ADR 0002](docs/adr/0002-outbox-pattern.md)).

**O que acontece se o Kafka cair?** A API continua aceitando pedidos (só grava no Postgres). Os eventos
se acumulam na outbox (métrica `saga.outbox.pendentes`) e são publicados assim que o Kafka volta.
O teste `OutboxResilienciaIT` congela o broker no meio do teste e verifica exatamente isso.

**E se uma mensagem chegar duas vezes?** A outbox e o Kafka garantem entrega *pelo menos uma vez*.
Cada serviço grava os `eventId` processados em `processed_events`, na mesma transação do efeito do evento,
e ignora repetições ([ADR 0003](docs/adr/0003-consumidor-idempotente.md)).

**E uma mensagem que sempre falha?** `DefaultErrorHandler` com backoff exponencial (500 ms, 1 s, 2 s).
Esgotadas as tentativas, a mensagem vai para `<tópico>.DLT` com o motivo nos cabeçalhos. Erros permanentes
(JSON inválido, pedido inexistente) vão direto, sem retry ([ADR 0004](docs/adr/0004-retry-e-dead-letter-topic.md)).

**Eventos fora de ordem entre tópicos.** O Kafka só garante ordem dentro de uma partição de um tópico.
Um `PagamentoAprovado` pode chegar ao order-service antes do `EstoqueReservado`. Cada handler confere o
status atual: o aprovado confirma o pedido mesmo se a reserva estiver atrasada, e a reserva atrasada é
ignorada. Atualizações concorrentes do mesmo pedido são barradas por `@Version` (lock otimista) e repetidas pelo retry.

**O que mudaria em produção**

- **Debezium (CDC)** lendo o WAL do Postgres no lugar do agendador da outbox: menos latência e nenhuma varredura.
- **Orquestração** se a saga crescer (ver a evolução abaixo).
- **Schema Registry** (Avro ou Protobuf) para versionar o contrato dos eventos em vez de JSON livre.
- Replicação no Kafka (`replicas` ≥ 3, `min.insync.replicas` = 2), segredos fora do compose e
  limpeza periódica das tabelas `outbox` e `processed_events`.

## Testes

```bash
./mvnw verify      # Windows: mvnw.cmd verify
```

Precisa de Docker rodando (os testes de integração usam Testcontainers).

| Tipo | Onde | O que verifica |
| --- | --- | --- |
| Unitário | `PedidoTest` | Máquina de estados completa, incluindo transições inválidas |
| Unitário | `ProdutoTest`, `ReservaDeEstoqueTest` | Reserva tudo ou nada, estoque nunca negativo, liberação única |
| Unitário | `RegraDeAprovacaoTest`, `EventMapperTest` | Regra de recusa e contrato do envelope |
| Integração | `PedidoSagaIT`, `EstoqueSagaIT`, `PagamentoSagaIT` | Kafka e Postgres reais: publica um evento, confere o banco e o evento de saída |
| Idempotência | `EstoqueSagaIT` | O mesmo `PagamentoRecusado` duas vezes devolve o estoque uma única vez |
| DLT | `*SagaIT` | JSON inválido e pedido inexistente vão para a DLT |
| Resiliência | `OutboxResilienciaIT` | Kafka fora do ar: o evento espera na outbox e sai quando ele volta |
| Ponta a ponta | `SagaE2ETest` | Stack inteira no compose: confirmado, compensação com estoque restaurado e sem estoque |

O teste ponta a ponta roda contra o compose:

```bash
docker compose up -d --build --wait
./mvnw -Pe2e -pl e2e-tests verify
```

## Observabilidade

- `correlationId` no cabeçalho HTTP `X-Correlation-Id`, no envelope, no cabeçalho Kafka e no MDC dos logs.
- Actuator: `/actuator/health` (com probes de liveness e readiness), `/actuator/metrics` e `/actuator/prometheus`.
- Métricas: `saga.pedidos.confirmados`, `saga.pedidos.cancelados{motivo}`, `saga.estoque.compensacoes`,
  `saga.pagamentos{status}`, `saga.outbox.pendentes`, `saga.outbox.publicados`,
  `saga.eventos.duplicados` e `saga.dlt.mensagens{topico}`.

```bash
curl -s http://localhost:8081/actuator/prometheus | grep saga_
```

## Estrutura

```text
saga-pedidos/
├── common-events/        envelope, tópicos e payloads (Java puro + Jackson)
├── common-infra/         outbox, idempotência, retry/DLT e correlationId (compartilhado)
├── order-service/        api · application · domain · infra
├── inventory-service/    api · application · domain · infra
├── payment-service/      api · application · domain · infra
├── e2e-tests/            teste ponta a ponta (perfil -Pe2e)
├── docker/postgres/      cria um banco e um usuário por serviço
├── docker-compose.yml    Kafka (KRaft), Postgres, Kafka UI e os 3 serviços
├── docs/
│   ├── arquitetura.md
│   └── adr/              decisões de arquitetura
└── .github/workflows/ci.yml
```

Cada serviço segue as mesmas camadas do [fixed-income-api](https://github.com/Gabrieltbernardes/fixed-income-api):
`domain` em Java puro (sem Spring), `application` com os casos de uso, `api` com os controllers e
`infra` com JPA e os listeners do Kafka. Detalhes em [`docs/arquitetura.md`](docs/arquitetura.md).

## CI/CD

`.github/workflows/ci.yml`:

- **build** (todo push na `main` e todo PR): `./mvnw -B verify` com unitários, integração e relatório JaCoCo.
- **e2e**: `docker compose up --build --wait` e o teste ponta a ponta.
- **docker** (só em push na `main`): publica uma imagem por serviço no GHCR
  (`ghcr.io/gabrieltbernardes/saga-<serviço>:latest` e `:<sha>`).

## Evolução (v2)

Trocar a coreografia por um `saga-orchestrator` que envia comandos (`ReservarEstoque`, `CobrarPagamento`,
`LiberarEstoque`) e guarda o estado da saga numa tabela própria. Manter as duas versões e comparar aqui:
acoplamento, visibilidade do fluxo, pontos de falha e esforço para adicionar um passo novo.

## Autor

**Gabriel Teixeira Bernardes** · [github.com/Gabrieltbernardes](https://github.com/Gabrieltbernardes)

Licença [MIT](LICENSE).
