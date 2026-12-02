# API de Solicitações de Atendimento

API REST (Java 21 + Spring Boot) em que clientes abrem solicitações em 3 etapas e analistas avaliam as solicitações das UFs que cobrem.

## Como rodar

```bash
docker compose up -d --build
```

Isso sobe a API (porta 8080), o PostgreSQL (5432) e o Elasticsearch (9200).

- Swagger: http://localhost:8080/swagger-ui.html
- ADMIN inicial, criado automaticamente: `admin@atendimento.com` / `admin123`

Testes (não precisam de Docker, usam banco em memória):

```bash
./mvnw test
```

## Perfis

| Perfil | Como é criado | O que pode fazer |
|---|---|---|
| CLIENT | `POST /auth/register` | Criar e enviar as **próprias** solicitações |
| ANALYST | Pelo ADMIN, com as UFs que cobre | Ver, analisar e decidir solicitações **das suas UFs** |
| ADMIN | Pelo ADMIN (o primeiro é criado no startup) | Tudo: cria usuários internos e define as UFs dos analistas |

## Fluxo da solicitação

```
CLIENT                                             ANALYST (UF da solicitação)
POST /solicitations              etapa 1 -> DRAFT
PUT  /solicitations/{id}/address etapa 2 (ViaCEP)
PUT  /solicitations/{id}/confirmation etapa 3
POST /solicitations/{id}/submit  -> SUBMITTED  -->  POST /analyst/solicitations/{id}/start  -> IN_REVIEW
                                                    POST /analyst/solicitations/{id}/decide -> APPROVED / REJECTED
```

- Só dá para editar em **DRAFT**, e as etapas seguem a ordem. O `currentStep` mostra até onde o cliente chegou, então ele pode parar e continuar depois.
- No **submit**, tudo é validado de novo. Se faltar algo, a resposta lista cada campo pendente:
  ```json
  { "status": 422, "message": "A solicitação não pode ser enviada: há campos ou etapas pendentes",
    "fields": [ { "field": "step2.cep", "message": "campo obrigatório" } ] }
  ```
- O `start` é opcional: o analista pode decidir direto de SUBMITTED.

### Regras das etapas

| Etapa | Campos |
|---|---|
| 1. Dados básicos | `serviceType` (INSTALLATION, MAINTENANCE, INSPECTION), `title` 3–80, `description` 20–1000 (com trim) |
| 2. Endereço | `cep` (rua, bairro, cidade e UF vêm do ViaCEP), `number` 1–20, `complement` opcional. CEP inválido ou ViaCEP fora do ar: a etapa não conclui |
| 3. Confirmação | `priority` (LOW, MEDIUM, HIGH), `preferredDate` não pode estar no passado, `estimatedValue` ≥ 0 (≥ 100 se HIGH), `termsAccepted` = true |

## Endpoints

| Método | Rota | Quem | O que faz |
|---|---|---|---|
| POST | `/auth/register` | público | Cria apenas CLIENT |
| POST | `/auth/login` | público | Devolve o token JWT |
| POST | `/admin/users` | ADMIN | Cria ANALYST (com `coverageStates`) ou ADMIN |
| POST | `/solicitations` | CLIENT | Cria o rascunho com a etapa 1 |
| GET | `/solicitations` | CLIENT | Lista as próprias solicitações |
| GET | `/solicitations/{id}` | CLIENT dono | Detalhe |
| PUT | `/solicitations/{id}/basic-data` | CLIENT dono | Etapa 1 (edição) |
| PUT | `/solicitations/{id}/address` | CLIENT dono | Etapa 2 |
| PUT | `/solicitations/{id}/confirmation` | CLIENT dono | Etapa 3 |
| POST | `/solicitations/{id}/submit` | CLIENT dono, em DRAFT | Envia para análise |
| GET | `/analyst/solicitations/{id}` | ANALYST da UF | Detalhe |
| POST | `/analyst/solicitations/{id}/start` | ANALYST da UF | SUBMITTED → IN_REVIEW |
| POST | `/analyst/solicitations/{id}/decide` | ANALYST da UF | APPROVE/REJECT + comentário (10–1000) |
| GET | `/analyst/solicitations/search` | ANALYST | Busca no Elasticsearch |

**Busca:** `q, status, serviceType, priority, state, dateFrom, dateTo, page, size, sort` (ex.: `sort=createdAt,desc`).
A resposta tem `items, page, size, total`. Para o ANALYST, o filtro de UF é **sempre** limitado ao coverage dele:
se ele pedir uma UF que não cobre, o resultado vem vazio. Rascunhos nunca aparecem na busca.

## Exemplo rápido (curl)

```bash
# cliente
curl -X POST localhost:8080/auth/register -H "Content-Type: application/json" \
  -d '{"name":"Maria","email":"maria@email.com","password":"123456"}'
TOKEN=$(curl -s -X POST localhost:8080/auth/login -H "Content-Type: application/json" \
  -d '{"email":"maria@email.com","password":"123456"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

curl -X POST localhost:8080/solicitations -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"serviceType":"INSTALLATION","title":"Instalar ar","description":"Instalacao de ar condicionado split"}'
curl -X PUT localhost:8080/solicitations/1/address -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"cep":"01001-000","number":"12A"}'
curl -X PUT localhost:8080/solicitations/1/confirmation -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"priority":"MEDIUM","preferredDate":"2030-01-10","estimatedValue":250,"termsAccepted":true}'
curl -X POST localhost:8080/solicitations/1/submit -H "Authorization: Bearer $TOKEN"
```

## Organização do código

```
controller/   recebe o HTTP e repassa para o service (sem regra de negócio)
service/      regras de negócio: dono, UF, validação do submit
entity/       entidades JPA; a Solicitation controla as próprias mudanças de status
dto/          o que entra e sai da API (records com Bean Validation)
repository/   acesso ao PostgreSQL (Spring Data JPA)
search/       indexação e busca no Elasticsearch
client/       chamada ao ViaCEP
security/     geração do JWT e erros 401/403 em JSON
audit/        @Audit + aspecto (AOP) que grava em audit_logs
exception/    ApiException e o handler que padroniza os erros em JSON
config/       segurança, Swagger e ADMIN inicial
```

### Segurança em 3 camadas

1. **Role**: `SecurityConfig` libera cada grupo de rotas para um perfil.
2. **Dono**: `SolicitationService` só deixa o cliente mexer nas próprias solicitações (403).
3. **UF**: `AnalystService` só deixa o analista ver e decidir solicitações das UFs que cobre (403), e força a UF na busca.

### Auditoria (AOP)

Métodos críticos têm `@Audit("ACAO")`: criar usuário interno, submit, start e decide.
Quando o método termina com sucesso, o `AuditAspect` grava ação, usuário e alvo na tabela `audit_logs`.

### Elasticsearch

A solicitação é indexada ao ser criada, a cada etapa salva, no submit, no start e na decisão.
O PostgreSQL é a fonte da verdade: se o Elasticsearch estiver fora, a operação continua e a falha fica registrada no log.
