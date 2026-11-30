#!/usr/bin/env bash
# Teste de mutacao manual.
# Cada mutante troca UM trecho do codigo (ex.: >= vira >) e roda a suite.
# Mutante "morto" = a suite falhou (bom: os testes pegaram o defeito).
# Mutante "sobrevivente" = a suite passou mesmo com o defeito (ruim: falta teste).
#
# Uso:  bash scripts/mutacao.sh            (precisa de mvn no PATH)
#       MVN=/caminho/do/mvn bash scripts/mutacao.sh
#       docker compose run --rm testes bash scripts/mutacao.sh
set -u

MVN="${MVN:-mvn}"
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
cd "$RAIZ"
SRC="src/main/java/br/edu/financas"
RELATORIO="target/mutacao.txt"

# id @ arquivo @ trecho original @ trecho mutante @ o que o mutante simula
MUTANTES=(
  "M01@Regras.java@idade >= IDADE_IDOSO@idade > IDADE_IDOSO@RN-01: 60 anos deixa de ser IDOSO"
  "M02@Regras.java@idade >= IDADE_JOVEM_MIN@idade > IDADE_JOVEM_MIN@RN-01: 15 anos deixa de ser JOVEM"
  "M03@Regras.java@idade <= IDADE_JOVEM_MAX@idade < IDADE_JOVEM_MAX@RN-01: 29 anos deixa de ser JOVEM"
  "M04@Regras.java@idade > IDADE_MAXIMA@idade >= IDADE_MAXIMA@RN-01: 130 anos passa a ser recusado"
  "M05@Regras.java@gasto.compareTo(limite) > 0@gasto.compareTo(limite) >= 0@RN-02: 100% vira ESTOURADO"
  "M06@Regras.java@gasto.compareTo(limite.multiply(LIMIAR_ATENCAO)) >= 0@gasto.compareTo(limite.multiply(LIMIAR_ATENCAO)) > 0@RN-02: 80% deixa de ser ATENCAO"
  "M07@Regras.java@dias <= DIAS_ALERTA_VENCIMENTO@dias < DIAS_ALERTA_VENCIMENTO@RN-03: 3 dias deixa de ser A_VENCER"
  "M08@Regras.java@if (hoje.isAfter(vencimento))@if (!hoje.isBefore(vencimento))@RN-03: vencendo hoje vira ATRASADA"
  "M09@Regras.java@valor.compareTo(LIMITE_GASTO_ALTO_IDOSO) > 0@valor.compareTo(LIMITE_GASTO_ALTO_IDOSO) >= 0@RN-04: 500,00 passa a alertar"
  "M10@Regras.java@familiaresAtuais < MAX_FAMILIARES@familiaresAtuais <= MAX_FAMILIARES@RN-05: aceita o 3o familiar"
  "M11@Regras.java@valorAtual.compareTo(valorAlvo) >= 0@valorAtual.compareTo(valorAlvo) > 0@RN-06: 100% nao conclui a meta"
  "M12@Regras.java@return Math.min(pct, 100);@return pct;@RN-06: percentual passa de 100"
  "M13@Regras.java@valor.compareTo(VALOR_MINIMO) < 0@valor.compareTo(VALOR_MINIMO) <= 0@RV-01: 0,01 passa a ser recusado"
  "M14@Regras.java@valor.compareTo(VALOR_MAXIMO) > 0@valor.compareTo(VALOR_MAXIMO) >= 0@RV-01: 1.000.000,00 passa a ser recusado"
  "M15@Servico.java@if (ator.id() == donoId) {@if (ator.id() == donoId || repo.familiaresDe(donoId).contains(ator.id())) {@RN-05: familiar passa a escrever"
  "M16@Servico.java@if (ator.id() != donoId && !repo.familiaresDe(donoId).contains(ator.id())) {@if (ator.id() != donoId) {@RN-05: familiar deixa de ler"
  "M17@Servico.java@data.isAfter(hoje())@data.isAfter(hoje().plusDays(1))@RV-02: aceita data de amanha"
  "M18@Servico.java@d.vencimento() != null && tipo != Tipo.DESPESA@false@RV-02: aceita vencimento em receita"
  "M19@Servico.java@YearMonth.from(t.data()).equals(mes)@true@RN-02: soma despesas de outros meses"
  "M20@Servico.java@if (!Regras.podeAdicionarFamiliar(atuais.size())) {@if (false) {@RN-05: ignora o limite de familiares"
  "M21@Servico.java@if (atorId == null) {@if (false) {@RF-08: deixa de exigir o cabecalho"
)

ARQUIVO_ATUAL=""
BACKUP=""
restaurar() {
  if [ -n "$BACKUP" ] && [ -f "$BACKUP" ]; then
    cp "$BACKUP" "$ARQUIVO_ATUAL"
    rm -f "$BACKUP"
    BACKUP=""
  fi
}
trap restaurar EXIT INT TERM

# Troca exatamente UMA ocorrencia do trecho; falha se achar 0 ou mais de 1.
aplicar() {
  perl -e '
    local $/; my ($f, $o, $m) = @ARGV;
    open(my $in, "<", $f) or die; my $s = <$in>; close $in;
    my $n = () = $s =~ /\Q$o\E/g;
    exit 3 if $n != 1;
    $s =~ s/\Q$o\E/$m/;
    open(my $out, ">", $f) or die; print $out $s; close $out;
  ' "$1" "$2" "$3"
}

rodar_suite() {
  "$MVN" -B -q test -Djacoco.skip=true 2>&1
}

mkdir -p target
echo "Conferindo se a suite passa sem mutantes..."
if ! rodar_suite > target/mutacao-base.log; then
  echo "A suite ja falha sem mutantes. Veja target/mutacao-base.log" >&2
  exit 2
fi

mortos=0; sobreviventes=0; invalidos=0
{
  echo "Teste de mutacao manual - $(date '+%Y-%m-%d %H:%M')"
  echo
  printf "%-4s %-13s %s\n" "ID" "RESULTADO" "MUTANTE"
} > "$RELATORIO"

for linha in "${MUTANTES[@]}"; do
  IFS='@' read -r id arquivo original mutante descricao <<< "$linha"
  ARQUIVO_ATUAL="$SRC/$arquivo"
  BACKUP="$(mktemp)"
  cp "$ARQUIVO_ATUAL" "$BACKUP"

  if ! aplicar "$ARQUIVO_ATUAL" "$original" "$mutante"; then
    resultado="INVALIDO"
    invalidos=$((invalidos + 1))
  else
    saida="$(rodar_suite)"
    if echo "$saida" | grep -q "COMPILATION ERROR"; then
      resultado="INVALIDO"
      invalidos=$((invalidos + 1))
    elif echo "$saida" | grep -qE "There are test failures|Tests run: [0-9]+, Failures: [1-9]|Errors: [1-9]"; then
      resultado="MORTO"
      mortos=$((mortos + 1))
    else
      resultado="SOBREVIVENTE"
      sobreviventes=$((sobreviventes + 1))
    fi
  fi
  restaurar
  printf "%-4s %-13s %s\n" "$id" "$resultado" "$descricao" | tee -a "$RELATORIO"
done

total=${#MUTANTES[@]}
{
  echo
  echo "Total: $total | mortos: $mortos | sobreviventes: $sobreviventes | invalidos: $invalidos"
  echo "Escore de mutacao: $((100 * mortos / total))%"
} | tee -a "$RELATORIO"

[ "$sobreviventes" -eq 0 ] && [ "$invalidos" -eq 0 ]
