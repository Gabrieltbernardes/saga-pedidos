# ADR 0001: Saga por coreografia em vez de orquestração

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Um pedido envolve três serviços com bancos separados (pedido, estoque e pagamento). Não há transação
distribuída (2PC) entre eles, e queremos consistência eventual com compensação em caso de falha.

Uma saga pode ser:

- **Coreografada:** cada serviço reage a eventos e publica o próximo. Ninguém coordena.
- **Orquestrada:** um orquestrador envia comandos para cada serviço e guarda o estado da saga.

## Decisão

Usar **coreografia** na v1.

## Consequências

**A favor**

- Menos peças: não existe um quarto serviço nem uma tabela de estado da saga.
- Serviços desacoplados: o estoque não sabe que o pagamento existe; só reage a `PedidoCriado` e
  `PagamentoRecusado`.
- Para três passos lineares, o fluxo ainda cabe na cabeça.

**Contra**

- O fluxo fica espalhado nos três serviços. Para entender a saga é preciso ler o código de todos
  (mitigado com os diagramas do README e o `correlationId` nos logs).
- Eventos chegam por tópicos diferentes, sem ordem garantida entre eles. O order-service precisa
  tolerar, por exemplo, `PagamentoAprovado` antes de `EstoqueReservado`.
- Cada evento precisa carregar o que o próximo passo precisa (o `EstoqueReservado` leva cliente e
  valor para o pagamento), o que acopla o contrato dos eventos.
- Acrescentar um passo (por exemplo, frete) exige mexer em vários serviços.

## Quando revisitar

Com mais de quatro ou cinco passos, regras condicionais ("se o cliente for VIP, pule a análise de
fraude") ou necessidade de ver o estado de todas as sagas num lugar só. A evolução planejada
(v2) é um `saga-orchestrator`, mantendo as duas versões para comparação.
