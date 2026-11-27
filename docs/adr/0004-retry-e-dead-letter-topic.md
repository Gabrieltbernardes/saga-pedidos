# ADR 0004: Retry com backoff exponencial e Dead Letter Topic

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Um listener pode falhar por motivos muito diferentes:

- **transitórios:** banco indisponível, conflito de versão (`@Version`), timeout;
- **permanentes:** JSON malformado, payload incompatível, pedido ou reserva inexistente.

Repetir um erro permanente só atrasa a partição (a mensagem seguinte espera). Desistir rápido de um
erro transitório perde mensagens que dariam certo segundos depois.

## Decisão

`DefaultErrorHandler` do Spring Kafka, configurado em `common-infra`:

- **Backoff exponencial:** 3 novas tentativas (500 ms, 1 s, 2 s), configurável em `saga.kafka.retry.*`.
- **DLT:** esgotadas as tentativas, o `DeadLetterPublishingRecoverer` publica em `<tópico>.DLT`, na mesma
  partição, com os cabeçalhos `kafka_dlt-exception-*` (classe, mensagem e stacktrace do erro).
- **Classificação:** toda exceção que estende `ErroPermanenteException` vai direto para a DLT, sem retry.
  `EventoInvalidoException`, `PedidoNaoEncontradoException` e `ReservaNaoEncontradaException` são
  permanentes; o resto é tratado como transitório.
- **Métrica:** `saga.dlt.mensagens{topico}`, para alertar quando algo cai na DLT.

As DLTs são criadas na subida com o mesmo número de partições dos tópicos de origem.

## Consequências

- Durante o retry, a partição fica parada (o retry é bloqueante). Aceitável para 3,5 s no pior caso.
- Mensagens na DLT exigem ação: inspecionar no Kafka UI, corrigir a causa e republicar no tópico original.

## Evolução

Para retries longos sem travar a partição: *non-blocking retries* (`@RetryableTopic`), com tópicos
intermediários `-retry-0`, `-retry-1`... Ficou de fora para manter o fluxo simples de acompanhar.
