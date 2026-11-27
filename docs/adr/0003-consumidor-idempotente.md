# ADR 0003: Consumidor idempotente com tabela processed_events

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Entre a outbox (que pode publicar duas vezes) e o Kafka (que reentrega se o offset não foi confirmado
antes de um rebalanceamento ou de uma queda), a mesma mensagem pode chegar mais de uma vez. Sem
proteção, um `PagamentoRecusado` duplicado devolveria o estoque duas vezes.

## Decisão

Cada serviço tem a tabela `processed_events (event_id PK)`. No início da transação do listener,
o `IdempotencyGuard`:

1. se o `eventId` já está na tabela, devolve `false` e o serviço ignora o evento;
2. senão, insere o `eventId` e devolve `true`.

O registro e o efeito do evento são gravados **na mesma transação**: ou os dois ficam, ou nenhum fica.
Se dois consumidores inserirem o mesmo id ao mesmo tempo, a chave primária rejeita o segundo, a
transação dele é desfeita e, no retry, ele encontra o id e ignora.

Além do `eventId`, as regras de negócio também se protegem (defesa em profundidade): uma reserva já
`LIBERADA` não é liberada de novo, e um pedido já cobrado não é cobrado outra vez.

## Consequências

- Uma consulta e um INSERT a mais por mensagem.
- A tabela cresce: em produção, apagar ids mais antigos que a retenção do tópico.
- Coberto pelo teste `pagamento_recusado_duplicado_devolve_o_estoque_uma_unica_vez`.

## Alternativas consideradas

- **Transações do Kafka (exactly-once):** só valem de Kafka para Kafka. Aqui o efeito é no Postgres.
- **Operações naturalmente idempotentes** (`UPDATE ... SET status = 'X'`): funcionam para status, mas não
  para somar e subtrair estoque.
