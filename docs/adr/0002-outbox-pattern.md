# ADR 0002: Outbox pattern para publicar eventos

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Ao criar um pedido, o serviço precisa gravar no Postgres e publicar `PedidoCriado` no Kafka. São dois
sistemas sem transação comum:

- grava e cai antes de publicar → o pedido existe, mas a saga nunca começa;
- publica e a transação do banco falha → os outros serviços reagem a um pedido que não existe.

## Decisão

Gravar o evento numa tabela `outbox` **na mesma transação** da mudança de estado. Um componente
separado (`OutboxPublisher`, `@Scheduled` a cada 1 s) lê as linhas pendentes, publica no Kafka e
marca `published_at`.

Detalhes:

- `OutboxWriter` usa `Propagation.MANDATORY`: gravar um evento fora de uma transação é erro de programação.
- A leitura usa `FOR UPDATE SKIP LOCKED`, para duas réplicas do mesmo serviço não publicarem o mesmo lote.
- O produtor tem timeouts curtos (`max.block.ms` 5 s, `delivery.timeout.ms` 8 s): com o Kafka fora,
  a varredura falha rápido e tenta de novo, em vez de ficar presa.
- A chave da mensagem é o `aggregate_id` (o `pedidoId`).

## Consequências

- A entrega passa a ser **pelo menos uma vez**: se o serviço cair entre publicar e marcar
  `published_at`, o evento sai de novo. Por isso os consumidores são idempotentes (ADR 0003).
- Latência de até ~1 s entre o commit e a publicação (o intervalo da varredura).
- A tabela cresce: em produção, um job apaga linhas publicadas há mais de N dias.

## Alternativa para produção

**Debezium (CDC)** lendo o WAL do Postgres e publicando cada INSERT na outbox, com o
*Outbox Event Router*. Elimina a varredura, reduz a latência e não exige código de publicação nos
serviços. Não foi usado na v1 para manter o ambiente local simples (sem Kafka Connect).
