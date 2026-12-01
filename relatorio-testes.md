# Relatório de Testes — Finanças para Idosos e Jovens (API) v1.0.0

| Item | Valor |
|---|---|
| Sistema / versão | API de finanças para idosos e jovens, versão 1.0.0 (tag `v1.0.0`) |
| Base da execução | Commit `40dbf50` (30/11/2026), [execução verde do CI](https://github.com/Gabex20X/a3-qualidade-software/actions/runs/46538965976). O link da execução do commit da tag está na capa da entrega |
| Documentos de origem | [plano-de-teste.md](plano-de-teste.md), [casos-de-teste.md](casos-de-teste.md) |
| Responsáveis | Gabriel Freitas, João Vitor, Eduardo Borba, Henrique Jacques, Matheus Silveira |

## 1. Escopo executado

**Testado** (conforme a seção 2.1 do plano), nos níveis unitário, integração e API:

- os 8 requisitos funcionais (RF-01 a RF-08);
- as 6 regras de negócio (RN-01 a RN-06) e as 2 regras de validação (RV-01, RV-02), com os valores-limite dos dois lados;
- os requisitos não funcionais RNF-01 (tempo de resposta), RNF-02 (nenhum erro 500), RNF-03 (precisão monetária) e RNF-04 (suíte rodando só com Docker, em até 5 minutos).

**Fora do escopo**, com os motivos registrados na seção 2.2 do plano: interface gráfica, voz e OCR, Open Finance, categorização automática, conteúdo educativo e gamificação, perfil Administrador, autenticação real, teste de carga, teste de segurança e concorrência.

**Desvios em relação ao plano:**

| Desvio | Impacto |
|---|---|
| O CT-14 (conta paga × vencimento) só foi automatizado no nível unitário, com objetos montados no teste. Nenhum teste envia `"paga": true` pela API | O caminho de leitura e gravação do campo `paga` não foi exercitado de ponta a ponta (ver seção 3) |
| O RNF-01 foi reescrito na revisão: em vez de "toda resposta em até 300 ms", vale para a listagem de 100 transações (CT-23) | O primeiro texto não era o que a coleção media. As outras requisições não têm limite de tempo |
| O cronograma atrasou cerca de 4 dias na Fase 3 (seção 8 do plano) | Sem impacto nos critérios de saída |

## 2. Resumo da execução

Todos os 24 casos de teste foram executados, de forma automatizada. A rastreabilidade (`scripts/rastreabilidade.sh`) confere que cada caso tem pelo menos um teste JUnit `ctXX_` ou uma requisição `[CT-XX]` no Postman.

| Nível | Ferramenta | Execuções | Aprovadas | Reprovadas | Bloqueadas |
|---|---|---|---|---|---|
| Unitário | JUnit 5 + Mockito (`RegrasTest`, `ServicoTest`) | 85 | 85 | 0 | 0 |
| Integração | JUnit 5 + SQLite + HTTP (`RepositorioSqliteTest`, `ServicoSqliteTest`, `ApiTest`) | 28 | 28 | 0 | 0 |
| API | Postman + Newman (65 requisições; o CT-23 repete uma delas 100 vezes) | 164 requisições / 395 asserções | 395 | 0 | 0 |
| **Casos de teste** | `casos-de-teste.md` | **24** | **24** | **0** | **0** |

- Os 10 casos de prioridade Alta (CT-01, 05, 06, 10, 11, 13, 15, 17, 18 e 20) foram aprovados.
- A contagem do JUnit inclui cada linha dos testes parametrizados como uma execução: são 113 no total.
- As 395 asserções do Newman incluem a asserção global "nunca responde 500", que roda em todas as 164 requisições.

**Prova de que os testes detectam defeitos:** o teste de mutação manual (`scripts/mutacao.sh`) injetou 21 defeitos no código: operadores de limite, permissões do familiar, filtro do mês, validação de data e exigência do cabeçalho. **Os 21 foram detectados.** A coleção Postman também foi conferida: rodando a API sem a data fixa, 4 asserções que dependem da data falharam, como esperado.

## 3. Cobertura

Medida pelo JaCoCo sobre `mvn verify`. A classe `App` (só o `main` e a leitura de variáveis de ambiente) fica fora da medição.

| Contador | Cobertos / total | % |
|---|---|---|
| Instrução | 2.918 / 2.964 | **98,4%** |
| Ramo | 178 / 200 | **89,0%** |
| Linha | 519 / 529 | 98,1% |
| Método | 141 / 141 | 100% |

O piso de 70% de instrução é verificado pelo `mvn verify` e passa com folga.

**O que não foi exercitado**, por ordem de relevância:

| Trecho | Por que ficou de fora | Risco |
|---|---|---|
| Campo `paga` enviado como `true`/`false` na criação de transação (`Servico.java:123`, `Api.java:287`) | Nenhum teste de serviço ou de API envia esse campo. O status PAGA só é testado na regra pura (CT-14) | **Médio**: um erro ao ler ou gravar `paga` não seria detectado. Seria preciso um caso de API "criar despesa paga e ver PAGA em /contas" |
| Validação de `categoria` e `descricao` obrigatórias (`Servico.java:113, 176, 254`) | Faltou caso negativo para esses campos | Baixo: a validação é simples, mas sem teste uma regressão passaria |
| Resposta 500 para erro inesperado (`Api.java:149`) e falha ao abrir o banco (`RepositorioSqlite.java:36`) | Exigem provocar falha de infraestrutura (disco, driver), o que não foi feito | Baixo: o RNF-02 mostra que entradas inválidas nunca chegam ao 500 |
| Idade maior que o limite de `int` (`Api.java:261`) | Valor extremo (ex.: 3000000000) não incluído no CT-04 | Baixo |
| Ramos `limite == null` e `valorAlvo == null` nas regras (`Regras.java:76, 114`) | O serviço valida o valor antes de chamar a regra, então esse ramo é defensivo | Muito baixo |

Também há um teste sem caso associado: o `saude_respondeOk` (`GET /health`) é um teste de fumaça, e o script de rastreabilidade o lista como "teste que não cita caso".

## 4. Defeitos encontrados

Foi encontrado **1 defeito real**, registrado na revisão por pares dos casos de teste (27/11).

| Campo | DEF-01 |
|---|---|
| Título | A mensagem de erro de `limite` e `valorAlvo` inválidos fala em "valor" |
| Severidade | Baixa (não altera o comportamento: o dado é recusado corretamente) |
| Prioridade | Baixa |
| Estado | **Aberto**: não foi corrigido na versão 1.0.0 |
| Casos relacionados | CT-12, CT-21 |
| Passos para reproduzir | 1. `POST /usuarios {"nome":"Carlos","idade":40}` · 2. Com `X-Usuario-Id` do usuário, `PUT /usuarios/{id}/orcamentos {"categoria":"saude","limite":0}` |
| Esperado | 400 com uma mensagem que cite o campo `limite` |
| Obtido | 400 com `{"erro":"valor deve estar entre 0.01 e 1000000.00"}`. O mesmo acontece com `valorAlvo` em `POST /usuarios/{id}/metas` |
| Causa | `Regras.validarValor` tem uma mensagem fixa e é reaproveitada para todos os campos monetários |
| Solução proposta | `validarValor(String campo, BigDecimal valor)`, usando o nome do campo na mensagem, mais um caso de teste para cada campo |

**Como os defeitos foram procurados:**
- teste de mutação manual (21 mutantes, todos detectados);
- revisão por pares do plano e dos casos de teste;
- casos negativos sistemáticos (400, 401, 403, 404, 405, 409);
- suposição de erro (JSON malformado, tipos errados, cabeçalho inválido);
- teste exploratório com `curl` na Fase 1.

Nenhuma falha foi encontrada nas regras de negócio.

**Observações que não são defeitos** (registradas para decisão futura):
- O campo `tipo` diferencia maiúsculas: `"despesa"` é recusado e só `"DESPESA"` é aceito. Isso é coerente com a especificação, mas pode confundir quem usa a API.
- O `PUT /transacoes/{id}` substitui a transação inteira. Se a `data` for omitida, ela volta a ser a data de hoje.

## 5. Métricas

| Métrica | Valor | Fonte |
|---|---|---|
| Densidade de defeitos | 1 defeito / 1,27 KLOC = **0,79 defeito por KLOC** | Seção 4; 1.271 linhas em `src/main` |
| Taxa de aprovação | **100%**: JUnit 113/113, Newman 395/395 asserções, casos 24/24 | Surefire, Newman |
| Escore de mutação | **100%** (21/21 mutantes detectados) | `target/mutacao.txt` |
| Rastreabilidade | **100%**: 8/8 RF, 6/6 RN, 2/2 RV, 4/4 RNF; 24/24 casos automatizados | `scripts/rastreabilidade.sh` |
| Cobertura de instrução / ramo | 98,4% / 89,0% | JaCoCo |
| Tempo da suíte (CI, 30/11) | `mvn verify` 29 s · `docker compose run --rm testes` 51 s · mutação 194 s · Newman no Docker 51 s | GitHub Actions |
| Proporção teste / código | 1.207 linhas de teste para 1.271 de sistema (≈ 0,95) | `wc -l` |

## 6. Conclusão

**Critérios de saída do plano (seção 5):**

| Critério | Resultado |
|---|---|
| 100% dos casos de prioridade Alta executados e aprovados | ✅ 10/10 |
| ≥ 95% de todos os casos aprovados | ✅ 24/24 (100%) |
| Cobertura de instrução ≥ 70%, com análise do que ficou fora | ✅ 98,4%, analisada na seção 3 |
| 0 defeitos de severidade Crítica ou Alta em aberto | ✅ Só o DEF-01, de severidade Baixa |
| Todos os mutantes manuais detectados (mínimo 3) | ✅ 21/21 |
| CI verde no commit da tag de entrega | ✅ Conferido no commit da tag (link na capa) |
| Rastreabilidade completa | ✅ Todos os requisitos com caso; todos os casos com teste |

**Decisão: a versão 1.0.0 está apta a ser liberada para demonstração e homologação, mas não para produção com dados reais.**

Todos os critérios de saída foram atendidos, nenhum defeito grave está aberto e a suíte provou que detecta defeitos (21/21 mutantes). A liberação vale com estas ressalvas:

1. **Autenticação (risco alto, se fosse para produção).** A identificação pelo cabeçalho `X-Usuario-Id` foi uma simplificação de escopo: qualquer cliente pode se passar por outro usuário. As permissões (dono, familiar, terceiro) estão corretas e testadas, mas só protegem os dados quando houver uma autenticação real. **Isso impede o uso em produção.**
2. **Lacunas de cobertura (risco médio).** O campo `paga` não é testado de ponta a ponta, e os campos obrigatórios `categoria` e `descricao` não têm caso negativo (seção 3).
3. **DEF-01 aberto (risco baixo).** A mensagem de erro é imprecisa, mas o comportamento está correto.
4. **Desempenho e concorrência não avaliados sob carga (risco baixo para o uso previsto).** O RNF-01 foi verificado só com 100 transações e um usuário por vez.

**Recomendações para a próxima versão:**
- implementar autenticação com token;
- corrigir o DEF-01;
- adicionar à coleção os casos "despesa paga" e "categoria/descrição ausentes";
- fazer um teste de carga com JMeter antes de qualquer uso com muitos usuários.
