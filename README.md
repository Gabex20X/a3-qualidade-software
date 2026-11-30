# Finanças para Idosos e Jovens — A3 de Garantia da Qualidade de Software

API REST de gestão financeira pessoal com regras adaptadas ao perfil do usuário (idoso, jovem ou padrão)
e acompanhamento por familiar. O tema vem do pré-projeto do grupo; aqui o foco é **testar** o sistema.

> Integrantes: Gabriel Freitas (1292511102), João Vitor (1292518870), Eduardo Borba (1292518928), Henrique Jacques (1292627280) e Matheus Silveira (1292511271)

## Como rodar (só precisa do Docker)

```bash
docker compose up --build          # sobe a API em http://localhost:8080
docker compose run --rm testes     # roda a suíte de testes com cobertura (falha abaixo de 70%)
docker compose run --rm testes bash scripts/mutacao.sh   # teste de mutação manual
```

Sem Docker (JDK 21 + Maven): `mvn -B verify` e `java -jar target/financas-api.jar`.
Rastreabilidade casos × testes: `bash scripts/rastreabilidade.sh`.

## Testes

| Classe | Nível | O que cobre |
|---|---|---|
| `RegrasTest` | Unitário | Regras puras RN-01 a RN-06 e RV-01, valores-limite dos dois lados |
| `ServicoTest` | Unitário | Casos de uso com dublê do repositório (Mockito) e relógio fixo: permissões, validações, alertas |
| `RepositorioSqliteTest` | Integração | Persistência real em SQLite (CRUD, chave estrangeira, precisão monetária) |
| `ServicoSqliteTest` | Integração | Serviço + banco real (orçamento, contas, vínculos) |
| `ApiTest` | Integração | HTTP de verdade: API + serviço + SQLite (status, corpo e erros) |

Cada teste cita no nome o caso de [casos-de-teste.md](casos-de-teste.md) que automatiza (`ct06_...`).

Variáveis: `PORT` (8080), `DB_URL` (`jdbc:sqlite:dados/financas.db`) e `RELOGIO_FIXO` (ex.: `2026-12-03`, congela a data).

## Regras de negócio

| ID | Regra | Limites |
|---|---|---|
| RN-01 | Perfil por idade | 15–29 JOVEM · 60+ IDOSO · demais PADRÃO · fora de 0–130 recusado |
| RN-02 | Alerta de orçamento do mês | < 80% OK · 80%–100% ATENÇÃO · > 100% ESTOURADO |
| RN-03 | Situação da conta | vencida ATRASADA · 0–3 dias A_VENCER · paga PAGA |
| RN-04 | Gasto alto de idoso | despesa > R$ 500,00 gera `alertaFamiliar` |
| RN-05 | Familiar | só leitura (escrita → 403) · máximo 2 por idoso (3º → 409) |
| RN-06 | Metas de economia | percentual com teto 100 · CONCLUÍDA ao atingir o alvo |

## Endpoints

O usuário é identificado pelo cabeçalho `X-Usuario-Id` (sem ele → 401).

| Método | Rota | Descrição |
|---|---|---|
| POST | `/usuarios` | Cadastra usuário (`nome`, `idade`) |
| GET | `/usuarios/{id}` | Consulta usuário |
| POST | `/usuarios/{id}/transacoes` | Cria receita/despesa |
| GET | `/usuarios/{id}/transacoes` | Lista transações (dono ou familiar) |
| GET / PUT / DELETE | `/transacoes/{id}` | Consulta, altera, exclui |
| PUT | `/usuarios/{id}/orcamentos` | Define orçamento (`categoria`, `limite`) |
| GET | `/usuarios/{id}/orcamentos` | Status dos orçamentos no mês |
| GET | `/usuarios/{id}/contas` | Despesas com vencimento e situação |
| POST | `/usuarios/{id}/familiares` | Vincula familiar (`familiarId`) |
| POST / GET | `/usuarios/{id}/metas` | Cria / lista metas |
| POST | `/metas/{id}/aportes` | Aporta valor na meta |

## Estrutura

```
src/main/java/br/edu/financas/   código do sistema
src/test/java/br/edu/financas/   testes JUnit 5
.github/workflows/ci.yml          pipeline
plano-de-teste.md                 escopo, estratégia, critérios, riscos
casos-de-teste.md                 24 casos com técnica e rastreabilidade
scripts/                          mutação manual e rastreabilidade
relatorio-testes.md · postman/    (próximas fases)
```

## Uso de IA

- **Ferramenta e modelo:** Claude Code (Anthropic), modelo Claude Opus 5.5.
- **Memória do projeto:** [AGENTS.md](AGENTS.md).

### Registros

| # | Artefato | Pedido (resumo) | O que o agente errou ou omitiu | O que o grupo fez |
|---|---|---|---|---|
| 1 | Código do sistema | Gerar o esqueleto da API Java a partir do pré-projeto | Gerou ~1.270 linhas no sistema, acima da faixa de 300–700 sugerida no enunciado | _a preencher após a revisão do grupo_ |
| 2 | Plano de teste | Escrever o plano (escopo, estratégia, critérios, riscos) a partir do pré-projeto e do código | _a preencher após a revisão do grupo_ | _a preencher_ |
| 3 | Casos de teste | Derivar 15+ casos por valor-limite, partição e tabela de decisão, com rastreabilidade | Citou como exemplo um teste que não existe (`ct06_valorNosLimites`; o real é `ct06_valor_nosLimites`); usou "U" tanto para o usuário U quanto para o nível unitário; a coluna de nível ficou desatualizada depois da automação; texto ambíguo no CT-04 ("a) a e)"); não percebeu que a mensagem de erro do limite fala em "valor" (DEF-01) | Conferiu os resultados esperados contra a API (36 verificações); na revisão (27/11), corrigiu exemplo, legenda, níveis e texto, e registrou o DEF-01 |
| 4 | Testes automatizados | Automatizar os casos em JUnit (unitário com Mockito, integração com SQLite e HTTP) e criar a mutação manual | _a preencher após a revisão do grupo_ | Suíte validada pela mutação: 21/21 mutantes detectados |

_Os demais registros são adicionados conforme o projeto avança. Mínimo: 5 linhas, 4 tipos de artefato e 2 erros reais._

### Testes do agente quebrados de propósito

Todos os testes automatizados foram escritos com o agente. Antes de serem aceitos, o código foi quebrado de propósito
em 21 pontos (`scripts/mutacao.sh`): operadores de limite (`>=` → `>`), permissões do familiar, filtro do mês,
validação de data e exigência do cabeçalho. **Os 21 mutantes foram detectados** (a suíte ficou vermelha em todos).
O relatório sai em `target/mutacao.txt` e no artefato `relatorio-mutacao` do CI.

### Reflexão

_A preencher no fim do projeto._