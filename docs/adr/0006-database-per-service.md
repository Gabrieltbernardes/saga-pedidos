# ADR 0006: Um banco por serviço

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Se os serviços compartilhassem tabelas, qualquer um poderia ler ou alterar o estado do outro, e a saga
perderia o sentido: bastaria uma transação local para resolver tudo, ao custo de acoplar os serviços
pelo schema.

## Decisão

Cada serviço tem o próprio banco (`orders_db`, `inventory_db`, `payment_db`) e o próprio usuário
(`order_user`, `inventory_user`, `payment_user`). No ambiente local, os três bancos ficam no mesmo
container Postgres para economizar recursos, mas o script `docker/postgres/01-cria-bancos.sql` revoga
o `CONNECT` público: um usuário não consegue nem abrir conexão com o banco de outro serviço.

O schema de cada banco é versionado pelo Flyway do próprio serviço.

## Consequências

- O único jeito de um serviço saber do estado do outro é pelos eventos.
- Consultas que cruzam serviços (por exemplo, "pedidos com o status do pagamento") exigem compor dados
  de eventos (uma *read model*), não um JOIN.
- Em produção, cada banco poderia estar numa instância diferente sem mudar uma linha de código.
