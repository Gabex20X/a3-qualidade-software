package br.edu.financas;

import br.edu.financas.Modelo.Perfil;
import br.edu.financas.Modelo.StatusConta;
import br.edu.financas.Modelo.StatusMeta;
import br.edu.financas.Modelo.StatusOrcamento;
import br.edu.financas.Modelo.Tipo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static br.edu.financas.Fixtures.HOJE;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Nivel unitario: regras puras, sem banco e sem relogio do sistema. */
class RegrasTest {

    // CT-01, CT-02, CT-03 (RN-01): limites 14|15, 29|30, 59|60 e os extremos validos 0 e 130
    @ParameterizedTest(name = "idade {0} -> {1}")
    @CsvSource({"0,PADRAO", "14,PADRAO", "15,JOVEM", "29,JOVEM", "30,PADRAO", "59,PADRAO", "60,IDOSO", "130,IDOSO"})
    void ct01_ct02_ct03_perfilPorIdade_nosLimites(int idade, Perfil esperado) {
        // Arrange: idade vinda do CsvSource
        // Act
        Perfil perfil = Regras.perfilPorIdade(idade);
        // Assert
        assertEquals(esperado, perfil);
    }

    // CT-03 (RN-01): -1 e 131 ficam fora de 0..130
    @ParameterizedTest(name = "idade invalida {0}")
    @ValueSource(ints = {-1, 131})
    void ct03_idadeForaDoIntervalo_eRecusada(int idade) {
        // Arrange: idade vinda do ValueSource
        // Act
        Erros.Validacao erro = assertThrows(Erros.Validacao.class, () -> Regras.perfilPorIdade(idade));
        // Assert
        assertEquals("idade deve estar entre 0 e 130", erro.getMessage());
    }

    // CT-06 (RV-01): 0,00 | 0,01 e 1.000.000,00 | 1.000.000,01
    @ParameterizedTest(name = "valor {0} aceito? {1}")
    @CsvSource({"0.00,false", "0.01,true", "1000000.00,true", "1000000.01,false"})
    void ct06_valor_nosLimites(String valor, boolean aceito) {
        // Arrange
        BigDecimal v = new BigDecimal(valor);
        // Act + Assert
        if (aceito) {
            assertDoesNotThrow(() -> Regras.validarValor(v));
        } else {
            Erros.Validacao erro = assertThrows(Erros.Validacao.class, () -> Regras.validarValor(v));
            assertEquals("valor deve estar entre 0.01 e 1000000.00", erro.getMessage());
        }
    }

    // CT-07 (RV-01): casas decimais e sinal
    @ParameterizedTest(name = "valor {0} aceito? {1}")
    @CsvSource({"10.001,false", "10.10,true", "-5.00,false"})
    void ct07_valor_casasDecimaisESinal(String valor, boolean aceito) {
        // Arrange
        BigDecimal v = new BigDecimal(valor);
        // Act + Assert
        if (aceito) {
            assertDoesNotThrow(() -> Regras.validarValor(v));
        } else {
            assertThrows(Erros.Validacao.class, () -> Regras.validarValor(v));
        }
    }

    // CT-07 (RV-01): valor ausente
    @Test
    void ct07_valorAusente_eRecusado() {
        // Arrange: valor nulo
        // Act
        Erros.Validacao erro = assertThrows(Erros.Validacao.class, () -> Regras.validarValor(null));
        // Assert
        assertEquals("valor e obrigatorio", erro.getMessage());
    }

    // CT-11 (RN-02): limite 100,00 -> 79,99 | 80,00 e 100,00 | 100,01
    @ParameterizedTest(name = "gasto {0} de 100.00 -> {1}")
    @CsvSource({"0.00,OK", "79.99,OK", "80.00,ATENCAO", "100.00,ATENCAO", "100.01,ESTOURADO"})
    void ct11_statusOrcamento_nosLimites(String gasto, StatusOrcamento esperado) {
        // Arrange
        BigDecimal limite = new BigDecimal("100.00");
        // Act
        StatusOrcamento status = Regras.statusOrcamento(new BigDecimal(gasto), limite);
        // Assert
        assertEquals(esperado, status);
    }

    // CT-12 (RN-02): limite zero ou negativo e recusado
    @ParameterizedTest(name = "limite {0} recusado")
    @ValueSource(strings = {"0.00", "-1.00"})
    void ct12_limiteNaoPositivo_eRecusado(String limite) {
        // Arrange
        BigDecimal l = new BigDecimal(limite);
        // Act + Assert
        assertThrows(Erros.Validacao.class, () -> Regras.statusOrcamento(BigDecimal.ONE, l));
    }

    // CT-13 (RN-03): hoje = 03/12; vencimento em +4, +3, 0 e -1 dias
    @ParameterizedTest(name = "vencimento {0} -> {1}")
    @CsvSource({"2026-12-07,EM_DIA", "2026-12-06,A_VENCER", "2026-12-03,A_VENCER", "2026-12-02,ATRASADA"})
    void ct13_statusConta_nosLimites(String vencimento, StatusConta esperado) {
        // Arrange
        LocalDate venc = LocalDate.parse(vencimento);
        // Act
        StatusConta status = Regras.statusConta(venc, false, HOJE);
        // Assert
        assertEquals(esperado, status);
    }

    // CT-14 (RN-03): tabela de decisao paga x vencimento
    @ParameterizedTest(name = "paga={0}, vencimento em {1} dias -> {2}")
    @CsvSource({"true,-10,PAGA", "true,10,PAGA", "false,-10,ATRASADA", "false,10,EM_DIA"})
    void ct14_tabelaDeDecisao_pagaXVencimento(boolean paga, int dias, StatusConta esperado) {
        // Arrange
        LocalDate venc = HOJE.plusDays(dias);
        // Act
        StatusConta status = Regras.statusConta(venc, paga, HOJE);
        // Assert
        assertEquals(esperado, status);
    }

    // CT-15 (RN-04): 500,00 nao alerta; 500,01 alerta
    @ParameterizedTest(name = "despesa de idoso {0} -> alerta {1}")
    @CsvSource({"500.00,false", "500.01,true"})
    void ct15_alertaIdoso_noLimiteDe500(String valor, boolean esperado) {
        // Arrange
        BigDecimal v = new BigDecimal(valor);
        // Act
        boolean alerta = Regras.exigeAlertaFamiliar(Perfil.IDOSO, Tipo.DESPESA, v);
        // Assert
        assertEquals(esperado, alerta);
    }

    // CT-16 (RN-04): tabela de decisao perfil x tipo x valor
    @ParameterizedTest(name = "{0} {1} {2} -> alerta {3}")
    @CsvSource({
            "IDOSO,DESPESA,9000.00,true",
            "IDOSO,DESPESA,100.00,false",
            "IDOSO,RECEITA,9000.00,false",
            "JOVEM,DESPESA,9000.00,false",
            "PADRAO,DESPESA,9000.00,false"})
    void ct16_alerta_tabelaDeDecisao(Perfil perfil, Tipo tipo, String valor, boolean esperado) {
        // Arrange
        BigDecimal v = new BigDecimal(valor);
        // Act
        boolean alerta = Regras.exigeAlertaFamiliar(perfil, tipo, v);
        // Assert
        assertEquals(esperado, alerta);
    }

    // CT-18 (RN-05): com 0 ou 1 vinculo pode adicionar; com 2 nao
    @ParameterizedTest(name = "{0} familiares -> pode adicionar {1}")
    @CsvSource({"0,true", "1,true", "2,false"})
    void ct18_limiteDeFamiliares(int atuais, boolean esperado) {
        // Arrange: quantidade vinda do CsvSource
        // Act
        boolean pode = Regras.podeAdicionarFamiliar(atuais);
        // Assert
        assertEquals(esperado, pode);
    }

    // CT-21 (RN-06): 99,99 de 100 -> 99% em andamento; 100 -> concluida; acima -> teto 100%
    @ParameterizedTest(name = "{0} de 100.00 -> {1}% {2}")
    @CsvSource({"0.00,0,EM_ANDAMENTO", "99.99,99,EM_ANDAMENTO", "100.00,100,CONCLUIDA", "150.00,100,CONCLUIDA"})
    void ct21_progressoDaMeta(String atual, int pctEsperado, StatusMeta statusEsperado) {
        // Arrange
        BigDecimal alvo = new BigDecimal("100.00");
        BigDecimal valorAtual = new BigDecimal(atual);
        // Act
        int pct = Regras.percentualMeta(valorAtual, alvo);
        StatusMeta status = Regras.statusMeta(valorAtual, alvo);
        // Assert
        assertEquals(pctEsperado, pct);
        assertEquals(statusEsperado, status);
    }

    // CT-21 (RN-06): alvo zero e recusado
    @Test
    void ct21_alvoZero_eRecusado() {
        // Arrange
        BigDecimal alvo = BigDecimal.ZERO;
        // Act + Assert
        assertThrows(Erros.Validacao.class, () -> Regras.percentualMeta(BigDecimal.ONE, alvo));
    }
}
