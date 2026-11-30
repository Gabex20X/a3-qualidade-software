# Changelog

Formato baseado em [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e versionamento [SemVer](https://semver.org/lang/pt-BR/).

## [Nao publicado]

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
