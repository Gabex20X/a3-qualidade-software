# Changelog

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e versionamento [SemVer](https://semver.org/lang/pt-BR/).

## [1.0.0] - 2026-12-02

Versao de entrega da A3.

### Adicionado
- Relatorio de testes (`relatorio-testes.md`): escopo executado, resumo da execucao, cobertura lida, defeitos, metricas e conclusao.
- Secao "Uso de IA" do README completa: 6 registros com erros reais encontrados, reflexao.

### Alterado
- Plano de teste: responsaveis, cronograma planejado x realizado e RNF-01 alinhado ao que e medido (CT-23).
- Versao do projeto: 1.0.0.

### Corrigido
- `scripts/rastreabilidade.sh` passa a contar so os nomes das requisicoes Postman, e nao as mencoes dentro dos scripts.

### Conhecido
- DEF-01 (baixa): a mensagem de erro de `limite` e `valorAlvo` invalidos fala em "valor". Nao corrigido nesta versao.

## [0.4.0] - 2026-11-30 (fases 1 a 4)

### Adicionado
- Esqueleto do sistema: API REST de financas pessoais (usuarios, transacoes, orcamentos, contas, familiares, metas).
- Regras de negocio RN-01 a RN-06 em `Regras`.
- Persistencia em SQLite; relogio injetavel (`RELOGIO_FIXO`).
- Primeiros testes unitarios das regras (`RegrasTest`, valores-limite).
- Dockerfile e docker-compose.yml (servicos `app` e `testes`).
- Workflow do GitHub Actions (build, testes, cobertura e suite no Docker).
- Plano de teste: escopo e fora de escopo, 8 RF, regras com valores-limite, RNF mensuraveis, criterios e riscos.
- Casos de teste: 24 casos (CT-01 a CT-24) com tecnica, prioridade e matriz de rastreabilidade.
- Testes automatizados: unitarios (Regras, Servico com Mockito) e de integracao (SQLite real e API via HTTP), nomeados pelo caso que automatizam.
- Piso de cobertura de instrucao em 70% (JaCoCo).
- Scripts de mutacao manual (21 mutantes) e de rastreabilidade casos x testes; job de mutacao no CI.
- .gitattributes forcando LF em scripts, Dockerfile e YAML.
- Revisao dos casos de teste; defeito DEF-01 registrado (mensagem de erro do limite fala em "valor").
- Testes de API: colecao Postman v2.1 (65 requisicoes, CT-01 a CT-23) e environments docker/local.
- Servicos `app-teste` (banco descartavel, RELOGIO_FIXO) e `newman` no docker-compose (profile `api`).
- CI: job de testes de API com Newman e checagem de rastreabilidade casos x testes.
