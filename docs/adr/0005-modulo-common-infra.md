# ADR 0005: Módulo compartilhado common-infra

- **Status:** aceita
- **Data:** 2026-11-27

## Contexto

Outbox, consumidor idempotente, retry/DLT e propagação do `correlationId` são iguais nos três serviços.
Compartilhar código entre microsserviços cria acoplamento de deploy (mudar a biblioteca obriga a
atualizar todos); duplicar triplica a manutenção e convida a divergências sutis.

## Decisão

Dois módulos Maven compartilhados no monorepo:

- **`common-events`**: o contrato (envelope, tópicos, payloads). Java puro + Jackson.
- **`common-infra`**: só infraestrutura técnica, sem nenhuma regra de negócio. Os serviços incluem o
  módulo e escaneiam o pacote `io.github.gabrieltbernardes.saga`.

Cada serviço continua com o próprio banco: as tabelas `outbox` e `processed_events` são criadas pela
migração Flyway de cada serviço, no banco dele.

## Consequências

- Uma correção na outbox vale para os três serviços de uma vez.
- Como tudo está num monorepo com versão única, o acoplamento de deploy é aceitável aqui. Com times
  e repositórios separados, `common-infra` viraria uma biblioteca versionada (ou um *starter* do
  Spring Boot) e cada serviço escolheria quando atualizar.
- Regra para não virar um "módulo de tudo": regra de negócio nunca entra em `common-*`.
