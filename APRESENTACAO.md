# Apresentação: API de Solicitações de Atendimento

---

## 1. O problema em uma frase

Um **cliente** abre uma solicitação de atendimento em **3 etapas** (pode parar e continuar depois), envia para análise,
e um **analista** daquela **UF** analisa e decide (aprova ou rejeita). Tudo é **pesquisável** e as ações críticas são **auditadas**.

---

## 2. Stack

| Item | Tecnologia | Para quê |
|---|---|---|
| Linguagem / framework | Java 21 + Spring Boot 4 | Base da API |
| Banco | PostgreSQL 17 + Spring Data JPA | Dados oficiais (transacional) |
| Busca | Elasticsearch 9 + Spring Data Elasticsearch | Busca com filtros e paginação |
| Segurança | Spring Security + JWT (HS256) + BCrypt | Login, perfis, dono e UF |
| Validação | Bean Validation (`@NotBlank`, `@Size`...) | Regras de entrada |
| Auditoria | Spring AOP (`@Audit`) | Registrar ações críticas |
| Endereço | ViaCEP (RestClient) | Preencher endereço pelo CEP |
| Infra | Docker Compose | Sobe app + postgres + elastic |
| Testes | JUnit 5, Mockito, MockMvc, H2 | Unitários + integração |
| Extras | Swagger (springdoc) e tabela `audit_logs` | Documentação e histórico |

---

## 3. Arquitetura em camadas

```
HTTP -> Controller -> Service -> Repository -> PostgreSQL
                         |-> SolicitationSearchService -> Elasticsearch
                         |-> ViaCepClient -> ViaCEP
```

| Pacote | Responsabilidade |
|---|---|
| `controller` | Recebe a requisição, valida o corpo (`@Valid`) e chama o service. **Sem regra de negócio.** |
| `service` | Regras de negócio: dono, UF, validação do submit |
| `entity` | Entidades JPA. A `Solicitation` controla as próprias mudanças de status |
| `dto` | O que entra e sai da API (records). A entidade nunca é exposta direto |
| `repository` | Acesso ao banco (Spring Data JPA) |
| `search` | Documento e busca no Elasticsearch |
| `client` | Integração com o ViaCEP |
| `security` | Geração do token e respostas 401/403 em JSON |
| `audit` | Anotação `@Audit` e o aspecto que grava o log |
| `exception` | `ApiException` e o handler que padroniza os erros |
| `config` | Segurança, Swagger e criação do ADMIN inicial |

---

## 4. Modelo de dados

- **users**: id, name, email (único), password (BCrypt), role, createdAt
- **user_coverage_states**: as UFs de cada analista (`@ElementCollection`)
- **solicitations**: dono, status, currentStep, campos das 3 etapas, decisão (comentário, quem decidiu, quando) e datas
- **audit_logs**: action, userId (quem fez), targetId (em quem), createdAt
- **índice `solicitations`** no Elasticsearch: cópia de busca (title/description como *text*; status, UF, tipo e prioridade como *keyword*)

---

## 5. Perfis

| Perfil | Como nasce | Pode |
|---|---|---|
| CLIENT | `POST /auth/register` (sempre CLIENT) | Criar, editar (em DRAFT) e enviar **as próprias** solicitações |
| ANALYST | Criado pelo ADMIN com `coverageStates` | Ver, iniciar e decidir solicitações **das suas UFs** |
| ADMIN | Criado pelo ADMIN; o 1º nasce no startup | Tudo: cria usuários internos, define UFs, atua em qualquer UF |

---

## 6. Fluxo da solicitação

```
DRAFT --(submit)--> SUBMITTED --(start, opcional)--> IN_REVIEW --(decide)--> APPROVED / REJECTED
                         \_____________________(decide direto)____________________/
```

| Etapa | Endpoint | Regras |
|---|---|---|
| 1. Dados básicos | `POST /solicitations` (cria) e `PUT /solicitations/{id}/basic-data` (edita) | serviceType; title 3–80; description 20–1000 (com trim) |
| 2. Endereço | `PUT /solicitations/{id}/address` | CEP no ViaCEP preenche rua, bairro, cidade e UF; number 1–20 ("12A" vale); complemento opcional |
| 3. Confirmação | `PUT /solicitations/{id}/confirmation` | priority; preferredDate ≥ hoje; estimatedValue ≥ 0; termsAccepted = true; HIGH exige valor ≥ 100 |
| Envio | `POST /solicitations/{id}/submit` | Valida tudo de novo e lista o que falta |

- Só edita em **DRAFT**, e as etapas seguem a ordem (não dá para salvar a 3 sem a 2).
- `currentStep` = última etapa concluída. Editar uma etapa anterior não faz o `currentStep` voltar.

---

## 7. Endpoints obrigatórios: onde estão

| Endpoint do desafio | Implementação |
|---|---|
| `POST /auth/register`: cria apenas CLIENT | `AuthController` → `UserService.registerClient` (o perfil é fixo, não vem do corpo) |
| `POST /admin/users`: só ADMIN cria ANALYST/ADMIN | `SecurityConfig` (`/admin/**` = ADMIN) + `UserService.createInternalUser` (recusa CLIENT e exige UF para ANALYST) |
| `POST /solicitations/{id}/submit`: só o dono, em DRAFT | `SolicitationService.submit` (dono → 403, não-DRAFT → 409, incompleto → 422) |
| `GET /analyst/solicitations/{id}`: só UF do coverage | `AnalystService.findVisible` (fora do coverage → 403, rascunho → 404) |
| `POST /analyst/solicitations/{id}/start`: SUBMITTED → IN_REVIEW | `Solicitation.startReview()` |
| `POST /analyst/solicitations/{id}/decide`: APPROVE/REJECT + comentário 10–1000 | `DecisionRequest` + `Solicitation.decide()` |
| `GET /analyst/solicitations/search`: filtros + `items, page, size, total` | `AnalystService.search` + `SolicitationSearchService` |

Endpoints que acrescentei, e por quê:
- `POST /auth/login`: sem ele não há como obter o JWT.
- `GET /solicitations` e `GET /solicitations/{id}`: para o cliente "continuar de onde parou".
- `PUT .../basic-data`: para editar a etapa 1, já que a criação usa o `POST`.

---

## 8. Segurança em 3 camadas

1. **Role (perfil)**: no `SecurityConfig`, por rota:
   `/admin/**` → ADMIN · `/analyst/**` → ANALYST ou ADMIN · `/solicitations/**` → CLIENT · `/auth/**` → público.
2. **Dono**: no `SolicitationService.findOwned`: se a solicitação não é do cliente do token → 403.
3. **UF (coverage)**: no `AnalystService`: o analista só vê e decide UFs que cobre. Na busca, a UF é **forçada**:
   - sem `state` → busca em todas as UFs dele;
   - `state` que ele cobre → busca só nela;
   - `state` que ele não cobre → resultado vazio (o Elasticsearch nem é consultado).

**JWT:** no login, o `TokenService` gera um token assinado (HS256) com `sub` = id do usuário e `role` = perfil.
O Spring Security valida a assinatura e a expiração a cada requisição e transforma `role` em `ROLE_CLIENT`, `ROLE_ADMIN`...
O id do usuário **sempre vem do token**, nunca do corpo ou da URL, por isso ninguém consegue se passar por outra pessoa.

---

## 9. Multi-step com persistência parcial

- Cada etapa é um endpoint com seu próprio DTO validado. Se a etapa é válida, ela é **salva no banco** e o `currentStep` avança.
- O rascunho fica salvo: o cliente pode fechar e voltar depois (`GET /solicitations` mostra o `currentStep`).
- No **submit**, o `SolicitationValidator` confere tudo de novo, porque algo pode ter mudado (ex.: a data preferida virou passado).
  A resposta lista **cada campo pendente** com a etapa:

```json
{ "status": 422, "message": "A solicitação não pode ser enviada: há campos ou etapas pendentes",
  "fields": [ { "field": "step2.cep", "message": "campo obrigatório" },
              { "field": "step3.termsAccepted", "message": "os termos devem ser aceitos" } ] }
```

---

## 10. Elasticsearch

- **Quando indexa:** ao criar, a cada etapa salva, no submit, no start e na decisão (método `index` do `SolicitationSearchService`).
- **Mapeamento:** `title` e `description` como *text* (busca livre); status, tipo, prioridade, UF e cidade como *keyword* (filtro exato); datas como *date*.
- **Consulta:** uma `bool query`:
  - `must`: `multi_match` de `q` em título e descrição;
  - `filter`: status, serviceType, priority, UFs permitidas e período (`dateFrom`/`dateTo` sobre `createdAt`);
  - `must_not`: status DRAFT (rascunho nunca aparece para o analista).
- **Paginação e ordenação:** `page`, `size` (padrão 10, máximo 100) e `sort=campo,asc|desc`, com uma lista fixa de campos permitidos
  (createdAt, updatedAt, preferredDate, estimatedValue).
- **Fonte da verdade:** o PostgreSQL. Se o Elasticsearch cair, a operação principal continua e a falha vai para o log.

---

## 11. Auditoria com AOP

```java
@Audit("SUBMIT_SOLICITATION")
@Transactional
public SolicitationResponse submit(Long id, Long clientId) { ... }
```

- O `AuditAspect` usa `@AfterReturning`: roda **depois** que o método termina com sucesso.
- Ele grava em `audit_logs`: a ação, quem fez (id do token) e o alvo (id da resposta, via a interface `Identifiable`).
- Ações auditadas: `CREATE_INTERNAL_USER`, `SUBMIT_SOLICITATION`, `START_REVIEW`, `DECIDE_SOLICITATION`.
- **Por que AOP:** a auditoria é um interesse transversal. Fica num lugar só, e os services não ganham código de log.

---

## 12. Erros padronizados

O `GlobalExceptionHandler` e o `SecurityErrorHandler` devolvem sempre o mesmo formato:

```json
{ "timestamp": "...", "status": 400, "error": "Bad Request", "message": "Dados inválidos",
  "path": "/solicitations", "fields": [ { "field": "title", "message": "tamanho deve ser entre 3 e 80" } ] }
```

| Status | Quando |
|---|---|
| 400 | Bean Validation, JSON inválido, enum inexistente |
| 401 | Sem token, token inválido/expirado, login errado |
| 403 | Perfil sem acesso, não é o dono, UF fora do coverage |
| 404 | Não existe (ou é rascunho, para o analista) |
| 409 | Status atual não permite (editar fora de DRAFT, decidir duas vezes) |
| 422 | Regra de negócio: etapa fora de ordem, submit incompleto, CEP inexistente, ANALYST sem UF |
| 503 | ViaCEP fora do ar |

---

## 13. Testes

**Total: 21 testes, todos passando** (`./mvnw test`, sem precisar de Docker).

| Teste | O que garante |
|---|---|
| `SolicitationTest` (7) | `currentStep` avança, não pula etapa, não edita fora de DRAFT, fluxo de status |
| `SolicitationValidatorTest` (4) | Submit lista campos faltando, regra HIGH ≥ 100, data que virou passado |
| `SolicitationServiceTest` (4) | Regra de dono, submit incompleto não muda status, ViaCEP não é chamado à toa |
| `AnalystServiceTest` (5) | Coverage por UF, rascunho invisível, filtro de UF forçado na busca, ADMIN vê tudo |
| `SolicitationFlowIntegrationTest` (1) | Fluxo completo via HTTP real (MockMvc) + JWT + banco: cadastro → 3 etapas → submit → ADMIN cria analistas → analista de outra UF recebe 403 → start → approve → auditoria gravada |

No teste de integração, o ViaCEP e o Elasticsearch são simulados (mock) e o banco é H2 em memória,
para o teste ser rápido e rodar em qualquer máquina.

---

## 14. Como rodar (para a demo)

```bash
docker compose up -d --build
```

- API: http://localhost:8080 · Swagger: http://localhost:8080/swagger-ui.html
- ADMIN inicial: `admin@atendimento.com` / `admin123`

**Roteiro sugerido de demonstração (pelo Swagger):**
1. `POST /auth/register` (cliente) → `POST /auth/login` → clicar em **Authorize** e colar o token.
2. `POST /solicitations` → mostrar `status: DRAFT` e `currentStep: 1`.
3. `POST /solicitations/{id}/submit` → mostrar o **422 com a lista do que falta**.
4. `PUT .../address` com CEP `01001-000` → o endereço vem preenchido pelo ViaCEP.
5. `PUT .../confirmation` com HIGH e valor 50 → erro; com valor 150 → ok. Depois o submit.
6. Login como ADMIN → `POST /admin/users` criando um analista de SP e outro de RJ.
7. Login como analista de RJ → `GET /analyst/solicitations/{id}` → **403**; busca com `state=SP` → **vazia**.
8. Login como analista de SP → busca com `q=...` → `start` → `decide`.
9. Mostrar a tabela `audit_logs` no banco.

---

## 15. Perguntas que podem fazer, e as respostas

**Por que as regras de status ficam na entidade e não no service?**
Para que seja impossível colocar a solicitação num estado inválido, venha a chamada de onde vier. É encapsulamento (POO):
quem usa a classe só chama `submit()`, `startReview()` e `decide()`, e a própria classe garante as transições.

**Como o cliente "continua de onde parou"?**
Cada etapa salva no banco na hora. O `currentStep` mostra a última etapa concluída, e `GET /solicitations` lista os rascunhos.

**Por que validar de novo no submit, se cada etapa já foi validada?**
Porque algumas regras dependem do tempo (a data preferida pode ter virado passado) e porque o desafio pede uma validação completa
no submit, mostrando claramente o que falta.

**Por que o `start` é opcional?**
O desafio marca o start como "opcional, recomendado". Por isso o `decide` aceita SUBMITTED ou IN_REVIEW.

**Por que um rascunho dá 404 para o analista, e não 403?**
Rascunho ainda não foi enviado; para o analista ele "não existe". Assim, o analista nem fica sabendo que o rascunho existe.

**Como funciona o filtro de UF forçado?**
O service calcula as UFs permitidas *antes* de montar a consulta. O parâmetro `state` do usuário só consegue **restringir** a lista, nunca ampliar.

**Como o JWT é validado?**
Uso o *resource server* do Spring Security com uma chave secreta (HS256). Ele confere assinatura e expiração e lê o claim `role`.
Não há sessão no servidor (STATELESS), por isso o CSRF está desligado.

**Como a senha é guardada?**
Com hash BCrypt (`PasswordEncoder`). A senha pura nunca é salva nem devolvida.

**Como nasce o primeiro ADMIN?**
O `AdminInitializer` roda ao subir a aplicação e, se não houver nenhum ADMIN, cria um com os dados do `application.properties`.

**E se o Elasticsearch cair?**
O PostgreSQL é a fonte da verdade: a operação continua e a falha de indexação é logada. A busca fica indisponível até ele voltar.

**Por que a busca não vai no PostgreSQL?**
O desafio pede Elasticsearch, e ele é melhor para busca textual (relevância, análise de texto) e para filtros combinados com paginação.

**Por que o `ApiException` carrega o status HTTP?**
Simplicidade: uma única exceção com métodos de fábrica (`notFound`, `forbidden`, `conflict`...) e um handler só.

**Por que usar DTOs em vez de devolver a entidade?**
Para controlar o que entra e o que sai (a senha nunca vaza) e para a API não mudar quando a tabela mudar.

**Onde aparece SOLID?**
- *S*: cada classe tem um papel (o validator só valida, o search service só fala com o Elasticsearch, o ViaCepClient só busca CEP).
- *O*: uma nova ação auditada só precisa de `@Audit`, sem mexer no aspecto.
- *D*: os services recebem as dependências pelo construtor (injeção), o que permite os mocks nos testes.

**Por que H2 nos testes e não PostgreSQL?**
Para os testes rodarem em qualquer máquina, sem Docker. O próximo passo natural seria usar Testcontainers com PostgreSQL de verdade.

**Por que `ddl-auto=update` e não migrations?**
É suficiente para o escopo do desafio. Em produção eu usaria Flyway para versionar o banco.

---

## 16. Limitações conhecidas e próximos passos

| Ponto | O que eu faria depois |
|---|---|
| ADMIN define as UFs só na criação do analista | Endpoint para alterar o coverage |
| A indexação acontece antes do commit | Indexar só depois do commit (`@TransactionalEventListener`) |
| Não há endpoint de reindexação | Rotina para recriar o índice a partir do PostgreSQL |
| `ddl-auto=update` | Migrations com Flyway |
| Testes de integração com H2 e mocks | Testcontainers com PostgreSQL e Elasticsearch reais |
| Erro da regra HIGH aparece no campo `estimatedValueValidForPriority` | Validador customizado em nível de classe apontando para `estimatedValue` |
| Sem métricas | Micrometer + Actuator (extra do desafio) |
| Sem refresh token | Token de renovação, se o projeto crescer |

---

## 17. Checklist final dos requisitos

| Requisito | Status |
|---|---|
| Java 21 + Spring Boot | ✅ |
| PostgreSQL transacional | ✅ |
| Elasticsearch com filtros e paginação | ✅ |
| JWT + controle por role, dono e UF | ✅ |
| Docker Compose (app + postgres + elastic) | ✅ |
| Bean Validation + erros JSON padronizados | ✅ |
| AOP para auditoria (`@Audit`) | ✅ |
| Testes unitários + 1 teste de integração | ✅ (20 + 1) |
| 3 etapas com ViaCEP e rascunho | ✅ |
| Só edita em DRAFT; `currentStep` avança | ✅ |
| Submit com validação completa e lista de pendências | ✅ |
| Fluxo DRAFT → SUBMITTED → IN_REVIEW → APPROVED/REJECTED | ✅ |
| Analista só nas UFs do coverage (inclusive na busca) | ✅ |
| Indexação ao criar, salvar etapas, submit e decisão | ✅ |
| Os 7 endpoints obrigatórios | ✅ |
| Extras: tabela `audit_logs` e Swagger | ✅ |
| Extra: métricas com Micrometer | ❌ (não feito) |
