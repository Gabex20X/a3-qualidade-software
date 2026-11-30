#!/usr/bin/env bash
# Matriz de rastreabilidade: confere se cada caso CT-xx de casos-de-teste.md
# tem pelo menos um teste automatizado que o cita no nome (ctXX_...) ou,
# para os casos de API, uma requisicao da colecao Postman com [CT-XX] no nome.
#
# Uso: bash scripts/rastreabilidade.sh
set -u
cd "$(dirname "$0")/.."

casos=$(grep -oE '^## CT-[0-9]+' casos-de-teste.md | grep -oE '[0-9]+' | sort -u)
faltando=0

printf "%-6s %-7s %-7s %s\n" "CASO" "JUNIT" "POSTMAN" "TESTES"
for n in $casos; do
  junit=$(grep -rhoE "void [a-zA-Z0-9_]*ct${n}_[a-zA-Z0-9_]*" src/test/java 2>/dev/null | sed 's/void //' | sort -u)
  qtd_junit=$(printf "%s" "$junit" | grep -c . || true)
  qtd_postman=0
  if ls postman/*.json >/dev/null 2>&1; then
    # conta so os nomes das requisicoes ("name": "[CT-xx] ..."), nao as mencoes dentro dos scripts
    qtd_postman=$(grep -hoE "\"name\": \"\[CT-${n}\]" postman/*.json | wc -l | tr -d ' ')
  fi
  nomes=$(printf "%s" "$junit" | head -3 | tr '\n' ' ')
  printf "%-6s %-7s %-7s %s\n" "CT-$n" "$qtd_junit" "$qtd_postman" "$nomes"
  if [ "$qtd_junit" -eq 0 ] && [ "$qtd_postman" -eq 0 ]; then
    faltando=$((faltando + 1))
  fi
done

sem_caso=$(grep -rhoE "void [a-zA-Z0-9_]+\(" src/test/java | sed 's/void //; s/(//' \
  | grep -vE '^(ct[0-9]{2}_)' | grep -vE '^(abrir|fechar|subir|derrubar|criarServico|abrirBanco|fecharBanco|despesa)$' | sort -u)

echo
echo "Casos sem teste automatizado: $faltando"
if [ -n "$sem_caso" ]; then
  echo "Testes que nao citam caso (conferir): $(echo "$sem_caso" | tr '\n' ' ')"
fi
[ "$faltando" -eq 0 ]
