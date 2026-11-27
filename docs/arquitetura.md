# Arquitetura

## Visão geral

```mermaid
flowchart LR
    C([Cliente]) -- "POST /pedidos" --> O

    subgraph order-service
        O[API + PedidoService] --> OB[(orders_db<br/>pedidos · outbox · processed_events)]
    end
    subgraph inventory-service
        E[EstoqueService] --> EB[(inventory_db<br/>produtos · reservas · outbox · processed_events)]
    end
    subgraph payment-service
        P[PagamentoService] --> PB[(payment_db<br/>pagamentos · outbox · processed_events)]
    end

    OB -. outbox .-> K{{Kafka}}
    EB -. outbox .-> K
    PB -. outbox .-> K
    K --> O
    K --> E
    K --> P
```

Os serviços não se chamam por HTTP e não leem o banco um do outro. Cada um tem o próprio banco e o
próprio usuário no Postgres (no compose, os três bancos ficam no mesmo container, mas um usuário não
consegue nem conectar no banco dos outros).

## Camadas de cada serviço

O mesmo padrão do `fixed-income-api`:

| Camada | Conteúdo | Depende de |
| --- | --- | --- |
| `domain` | Agregados, regras e portas (`Pedidos`, `Produtos`, `Reservas`, `Pagamentos`). Java puro, sem Spring. | nada |
| `application` | Casos de uso transacionais: idempotência, regra do domínio, gravação e evento na outbox. | `domain`, `common-infra` |
| `api` | Controllers REST, DTOs, Problem Details. | `application` |
| `infra` | Adaptadores JPA das portas e listeners Kafka (só traduzem a mensagem e delegam). | `application`, `domain` |

Os agregados do domínio não têm anotações JPA: a camada `infra` tem entidades próprias e adaptadores
que convertem nos dois sentidos. Isso deixa as regras testáveis sem banco (os testes unitários de
domínio rodam em milissegundos).

## Módulos compartilhados

- **`common-events`**: o contrato entre os serviços. Envelope, nomes de tópicos, tipos de evento,
  payloads e o `EventMapper`. Só depende do Jackson.
- **`common-infra`**: infraestrutura de mensageria igual nos três serviços. Ver
  [ADR 0005](adr/0005-modulo-common-infra.md) sobre o trade-off de compartilhar código entre microsserviços.

| Classe | Papel |
| --- | --- |
| `OutboxWriter` | Grava o evento na tabela `outbox`; exige transação aberta (`MANDATORY`). |
| `OutboxPublisher` | `@Scheduled`: lê pendentes com `FOR UPDATE SKIP LOCKED`, publica e marca `published_at`. |
| `IdempotencyGuard` | Grava o `eventId` em `processed_events` ou avisa que já foi processado. |
| `KafkaErrorHandlingConfig` | `DefaultErrorHandler` com backoff exponencial e `DeadLetterPublishingRecoverer`. |
| `KafkaTopicsConfig` | Cria os seis tópicos e as seis DLTs na subida. |
| `CorrelationIdFilter` / `CorrelationIdRecordInterceptor` | Levam o `correlationId` do HTTP e do Kafka para o MDC. |

## Anatomia de um passo da saga

Exemplo: o inventory-service recebendo `PedidoCriado`.

```mermaid
sequenceDiagram
    participant K as Kafka
    participant L as EstoqueEventListener
    participant S as EstoqueService (@Transactional)
    participant DB as inventory_db
    participant Pub as OutboxPublisher (@Scheduled)

    K->>L: mensagem (chave = pedidoId)
    L->>S: reservarParaPedido(envelope)
    S->>DB: processed_events tem o eventId?
    alt já processado
        S-->>L: ignora
    else novo
        S->>DB: INSERT processed_events
        S->>DB: SELECT produtos FOR UPDATE
        S->>DB: UPDATE produtos, INSERT reservas
        S->>DB: INSERT outbox (EstoqueReservado)
        S-->>L: COMMIT (tudo ou nada)
    end
    L-->>K: commit do offset
    Pub->>DB: SELECT outbox pendente FOR UPDATE SKIP LOCKED
    Pub->>K: publica estoque.reservado
    Pub->>DB: UPDATE outbox SET published_at
```

Se qualquer passo falhar, a transação inteira é desfeita (inclusive o registro em `processed_events`),
o offset não é confirmado e a mensagem volta pelo retry.

## Garantias e limites

| Situação | Comportamento |
| --- | --- |
| Aplicação cai depois do commit e antes de publicar | O evento está na outbox e sai na próxima varredura. |
| Aplicação cai depois de publicar e antes de marcar `published_at` | O evento sai de novo; o consumidor descarta pelo `eventId`. |
| Kafka fora do ar | A API continua aceitando pedidos; a outbox acumula e esvazia quando o Kafka volta. |
| Mesma mensagem entregue duas vezes | Ignorada pelo `processed_events`. |
| Dois eventos do mesmo pedido ao mesmo tempo (tópicos diferentes) | `@Version` no pedido: o segundo dá conflito e passa pelo retry. |
| Duas reservas disputando o último item | `SELECT ... FOR UPDATE` nos produtos, sempre na mesma ordem de SKU. |
| Mensagem inválida | Erro permanente: vai direto para a DLT. |

A consistência entre os serviços é **eventual**: entre o `POST` e o status final, o pedido passa
alguns milissegundos como `PENDENTE`. Por isso o `POST` responde `202 Accepted`.
