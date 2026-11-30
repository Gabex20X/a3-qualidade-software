package br.edu.financas;

import br.edu.financas.Modelo.Meta;
import br.edu.financas.Modelo.Orcamento;
import br.edu.financas.Modelo.Perfil;
import br.edu.financas.Modelo.StatusConta;
import br.edu.financas.Modelo.StatusMeta;
import br.edu.financas.Modelo.StatusOrcamento;
import br.edu.financas.Modelo.Tipo;
import br.edu.financas.Modelo.Transacao;
import br.edu.financas.Modelo.Usuario;
import br.edu.financas.Servico.DadosTransacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static br.edu.financas.Fixtures.HOJE;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Nivel unitario: Servico isolado do banco com um duble (Mockito) do Repositorio
 * e com o relogio fixo em 03/12/2026.
 */
@ExtendWith(MockitoExtension.class)
class ServicoTest {

    private static final Usuario IDOSO = new Usuario(1, "Dona Maria", 60, Perfil.IDOSO);
    private static final Usuario FAMILIAR = new Usuario(2, "Familiar", 35, Perfil.PADRAO);
    private static final Usuario TERCEIRO = new Usuario(3, "Terceiro", 35, Perfil.PADRAO);
    private static final Usuario JOVEM = new Usuario(4, "Neto", 20, Perfil.JOVEM);
    private static final Usuario ADULTO = new Usuario(5, "Carlos", 40, Perfil.PADRAO);

    @Mock
    private Repositorio repo;

    private Servico servico;

    @BeforeEach
    void criarServico() {
        servico = new Servico(repo, Fixtures.RELOGIO);
        lenient().when(repo.buscarUsuario(anyLong())).thenReturn(Optional.empty());
        for (Usuario u : List.of(IDOSO, FAMILIAR, TERCEIRO, JOVEM, ADULTO)) {
            lenient().when(repo.buscarUsuario(u.id())).thenReturn(Optional.of(u));
        }
        lenient().when(repo.familiaresDe(anyLong())).thenReturn(List.of());
        lenient().when(repo.familiaresDe(IDOSO.id())).thenReturn(List.of(FAMILIAR.id()));
        lenient().when(repo.salvarTransacao(any())).thenAnswer(inv -> {
            Transacao t = inv.getArgument(0);
            return t.id() != 0 ? t : new Transacao(10, t.usuarioId(), t.tipo(), t.valor(), t.categoria(),
                    t.data(), t.vencimento(), t.paga(), t.descricao());
        });
    }

    private static DadosTransacao despesa(String valor) {
        return new DadosTransacao("DESPESA", new BigDecimal(valor), "saude", null, null, null, null);
    }

    private static Transacao transacao(long id, long usuarioId, Tipo tipo, String valor, String categoria,
                                       LocalDate data, LocalDate vencimento, boolean paga) {
        return new Transacao(id, usuarioId, tipo, new BigDecimal(valor), categoria, data, vencimento, paga, null);
    }

    // ---------- RF-01 ----------

    @Test
    void ct01_criarUsuario_derivaPerfilENormalizaNome() {
        // Arrange
        when(repo.salvarUsuario(any())).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        // Act
        servico.criarUsuario("  Dona Maria  ", 60);
        // Assert
        verify(repo).salvarUsuario(salvo.capture());
        assertEquals("Dona Maria", salvo.getValue().nome());
        assertEquals(Perfil.IDOSO, salvo.getValue().perfil());
    }

    @ParameterizedTest(name = "nome=[{0}] idade={1}")
    @CsvSource(value = {"NULO,30", "'   ',30", "Ana,NULO", "Ana,131"}, nullValues = "NULO")
    void ct03_ct04_usuarioInvalido_naoESalvo(String nome, Integer idade) {
        // Arrange: dados invalidos vindos do CsvSource
        // Act
        assertThrows(Erros.Validacao.class, () -> servico.criarUsuario(nome, idade));
        // Assert
        verify(repo, never()).salvarUsuario(any());
    }

    @Test
    void ct04_usuarioInexistente_eNaoEncontrado() {
        // Arrange: o duble devolve vazio para qualquer id nao cadastrado
        // Act + Assert
        assertThrows(Erros.NaoEncontrado.class, () -> servico.buscarUsuario(999));
    }

    // ---------- RF-02 ----------

    @Test
    void ct05_criarDespesa_normalizaCategoriaEUsaDataDeHoje() {
        // Arrange
        DadosTransacao dados = new DadosTransacao("DESPESA", new BigDecimal("120.50"), " Mercado ", null, null,
                null, "compras");
        ArgumentCaptor<Transacao> salva = ArgumentCaptor.forClass(Transacao.class);
        // Act
        Servico.TransacaoCriada criada = servico.criarTransacao(ADULTO.id(), ADULTO.id(), dados);
        // Assert
        verify(repo).salvarTransacao(salva.capture());
        Transacao t = salva.getValue();
        assertEquals(0, t.id());
        assertEquals(ADULTO.id(), t.usuarioId());
        assertEquals("mercado", t.categoria());
        assertEquals(HOJE, t.data());
        assertFalse(t.paga());
        assertEquals(10, criada.transacao().id());
        assertFalse(criada.alertaFamiliar());
    }

    @ParameterizedTest(name = "data = hoje + {0} dia(s) aceita? {1}")
    @CsvSource({"0,true", "1,false", "-30,true"})
    void ct08_dataDaTransacao_hojeEAmanha(int dias, boolean aceita) {
        // Arrange
        DadosTransacao dados = new DadosTransacao("DESPESA", BigDecimal.TEN, "t", HOJE.plusDays(dias), null, null, null);
        // Act + Assert
        if (aceita) {
            assertDoesNotThrow(() -> servico.criarTransacao(ADULTO.id(), ADULTO.id(), dados));
        } else {
            Erros.Validacao erro = assertThrows(Erros.Validacao.class,
                    () -> servico.criarTransacao(ADULTO.id(), ADULTO.id(), dados));
            assertEquals("data nao pode ser futura", erro.getMessage());
            verify(repo, never()).salvarTransacao(any());
        }
    }

    @ParameterizedTest(name = "regra {0}: tipo={1}, vencimento={2} -> aceita {3}")
    @CsvSource(value = {
            "1,DESPESA,false,true",
            "2,DESPESA,true,true",
            "3,RECEITA,false,true",
            "4,RECEITA,true,false",
            "5,TRANSFERENCIA,false,false",
            "6,NULO,false,false"}, nullValues = "NULO")
    void ct09_tabelaDeDecisao_tipoXVencimento(int regra, String tipo, boolean comVencimento, boolean aceita) {
        // Arrange
        LocalDate venc = comVencimento ? HOJE.plusDays(7) : null;
        DadosTransacao dados = new DadosTransacao(tipo, BigDecimal.TEN, "t", null, venc, null, null);
        // Act + Assert
        if (aceita) {
            assertDoesNotThrow(() -> servico.criarTransacao(ADULTO.id(), ADULTO.id(), dados));
        } else {
            assertThrows(Erros.Validacao.class, () -> servico.criarTransacao(ADULTO.id(), ADULTO.id(), dados));
        }
    }

    @Test
    void ct10_atualizar_mantemIdEDono() {
        // Arrange
        Transacao existente = transacao(10, ADULTO.id(), Tipo.DESPESA, "50.00", "mercado", HOJE, null, false);
        when(repo.buscarTransacao(10)).thenReturn(Optional.of(existente));
        DadosTransacao novos = new DadosTransacao("DESPESA", new BigDecimal("80.00"), "lazer", null, null, null, null);
        // Act
        Transacao atualizada = servico.atualizarTransacao(ADULTO.id(), 10, novos);
        // Assert
        assertEquals(10, atualizada.id());
        assertEquals(ADULTO.id(), atualizada.usuarioId());
        assertEquals(new BigDecimal("80.00"), atualizada.valor());
        assertEquals("lazer", atualizada.categoria());
    }

    @Test
    void ct10_excluirInexistente_eNaoEncontradoESemEfeito() {
        // Arrange
        when(repo.buscarTransacao(77)).thenReturn(Optional.empty());
        // Act
        assertThrows(Erros.NaoEncontrado.class, () -> servico.excluirTransacao(ADULTO.id(), 77));
        // Assert
        verify(repo, never()).excluirTransacao(anyLong());
    }

    // ---------- RF-03 ----------

    @Test
    void ct12_orcamento_somaSoDespesasDoMesEDaCategoria() {
        // Arrange
        when(repo.listarOrcamentos(ADULTO.id()))
                .thenReturn(List.of(new Orcamento(ADULTO.id(), "saude", new BigDecimal("100.00"))));
        when(repo.listarTransacoes(ADULTO.id())).thenReturn(List.of(
                transacao(1, ADULTO.id(), Tipo.DESPESA, "50.00", "saude", LocalDate.of(2026, 12, 1), null, false),
                transacao(2, ADULTO.id(), Tipo.DESPESA, "60.00", "saude", LocalDate.of(2026, 11, 30), null, false),
                transacao(3, ADULTO.id(), Tipo.RECEITA, "500.00", "saude", HOJE, null, false),
                transacao(4, ADULTO.id(), Tipo.DESPESA, "90.00", "lazer", HOJE, null, false)));
        // Act
        List<Servico.ResumoOrcamento> resumo = servico.statusOrcamentos(ADULTO.id(), ADULTO.id());
        // Assert
        assertEquals(1, resumo.size());
        assertEquals(0, new BigDecimal("50.00").compareTo(resumo.get(0).gasto()));
        assertEquals(StatusOrcamento.OK, resumo.get(0).status());
    }

    // ---------- RF-04 ----------

    @Test
    void ct13_ct14_contas_ordenadasPorVencimentoESemAsDespesasSemVencimento() {
        // Arrange
        when(repo.listarTransacoes(ADULTO.id())).thenReturn(List.of(
                transacao(1, ADULTO.id(), Tipo.DESPESA, "1.00", "a", HOJE, HOJE.plusDays(4), false),
                transacao(2, ADULTO.id(), Tipo.DESPESA, "1.00", "a", HOJE, HOJE.minusDays(1), false),
                transacao(3, ADULTO.id(), Tipo.DESPESA, "1.00", "a", HOJE, null, false),
                transacao(4, ADULTO.id(), Tipo.DESPESA, "1.00", "a", HOJE, HOJE.minusDays(10), true)));
        // Act
        List<Servico.ResumoConta> contas = servico.contas(ADULTO.id(), ADULTO.id());
        // Assert
        assertEquals(List.of(4L, 2L, 1L), contas.stream().map(c -> c.transacao().id()).toList());
        assertEquals(List.of(StatusConta.PAGA, StatusConta.ATRASADA, StatusConta.EM_DIA),
                contas.stream().map(Servico.ResumoConta::status).toList());
    }

    // ---------- RF-05 ----------

    @ParameterizedTest(name = "usuario {0}, despesa {1} -> alerta {2}")
    @CsvSource({"1,500.00,false", "1,500.01,true", "5,9000.00,false", "4,9000.00,false"})
    void ct15_ct16_alerta_dependeDoPerfilDoDono(long usuarioId, String valor, boolean esperado) {
        // Arrange
        DadosTransacao dados = despesa(valor);
        // Act
        Servico.TransacaoCriada criada = servico.criarTransacao(usuarioId, usuarioId, dados);
        // Assert
        assertEquals(esperado, criada.alertaFamiliar());
    }

    // ---------- RF-06 / RF-08: permissoes ----------

    @Test
    void ct17_familiarNaoEscreve_eRecebeMensagemDeSomenteLeitura() {
        // Arrange
        DadosTransacao dados = despesa("10.00");
        // Act
        Erros.Proibido erro = assertThrows(Erros.Proibido.class,
                () -> servico.criarTransacao(FAMILIAR.id(), IDOSO.id(), dados));
        // Assert
        assertEquals("familiar tem acesso somente leitura", erro.getMessage());
        verify(repo, never()).salvarTransacao(any());
    }

    @Test
    void ct17_terceiroNaoEscreveNemLe() {
        // Arrange
        DadosTransacao dados = despesa("10.00");
        // Act + Assert
        assertThrows(Erros.Proibido.class, () -> servico.criarTransacao(TERCEIRO.id(), IDOSO.id(), dados));
        assertThrows(Erros.Proibido.class, () -> servico.listarTransacoes(TERCEIRO.id(), IDOSO.id()));
        verify(repo, never()).salvarTransacao(any());
        verify(repo, never()).listarTransacoes(anyLong());
    }

    @Test
    void ct17_familiarLe() {
        // Arrange
        List<Transacao> doIdoso = List.of(transacao(1, IDOSO.id(), Tipo.DESPESA, "1.00", "a", HOJE, null, false));
        when(repo.listarTransacoes(IDOSO.id())).thenReturn(doIdoso);
        // Act
        List<Transacao> lidas = servico.listarTransacoes(FAMILIAR.id(), IDOSO.id());
        // Assert
        assertEquals(doIdoso, lidas);
    }

    @Test
    void ct17_familiarNaoAlteraOrcamentoNemMeta() {
        // Arrange
        when(repo.buscarMeta(20)).thenReturn(Optional.of(
                new Meta(20, IDOSO.id(), "Reserva", new BigDecimal("100.00"), BigDecimal.ZERO)));
        // Act + Assert
        assertThrows(Erros.Proibido.class,
                () -> servico.definirOrcamento(FAMILIAR.id(), IDOSO.id(), "saude", BigDecimal.TEN));
        assertThrows(Erros.Proibido.class,
                () -> servico.criarMeta(FAMILIAR.id(), IDOSO.id(), "Reserva", BigDecimal.TEN));
        assertThrows(Erros.Proibido.class, () -> servico.aportar(FAMILIAR.id(), 20, BigDecimal.TEN));
        verify(repo, never()).salvarOrcamento(any());
        verify(repo, never()).salvarMeta(any());
    }

    @Test
    void ct18_terceiroFamiliar_eConflitoENaoGrava() {
        // Arrange: o idoso ja tem 2 familiares (2 e 3)
        when(repo.familiaresDe(IDOSO.id())).thenReturn(List.of(FAMILIAR.id(), TERCEIRO.id()));
        // Act
        Erros.Conflito erro = assertThrows(Erros.Conflito.class,
                () -> servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), ADULTO.id()));
        // Assert
        assertEquals("limite de 2 familiares atingido", erro.getMessage());
        verify(repo, never()).vincularFamiliar(anyLong(), anyLong());
    }

    @Test
    void ct18_segundoFamiliar_eAceito() {
        // Arrange: o idoso tem 1 familiar (2)
        // Act
        servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), ADULTO.id());
        // Assert
        verify(repo).vincularFamiliar(IDOSO.id(), ADULTO.id());
    }

    @Test
    void ct18_familiarRepetido_eConflito() {
        // Arrange: FAMILIAR ja esta vinculado
        // Act
        Erros.Conflito erro = assertThrows(Erros.Conflito.class,
                () -> servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), FAMILIAR.id()));
        // Assert
        assertEquals("familiar ja vinculado", erro.getMessage());
    }

    @Test
    void ct19_vinculosInvalidos() {
        // Arrange: usuarios do duble
        // Act + Assert
        assertEquals("apenas usuarios idosos podem vincular familiares", assertThrows(Erros.Validacao.class,
                () -> servico.vincularFamiliar(JOVEM.id(), JOVEM.id(), ADULTO.id())).getMessage());
        assertEquals("usuario nao pode ser familiar de si mesmo", assertThrows(Erros.Validacao.class,
                () -> servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), IDOSO.id())).getMessage());
        assertEquals("familiarId e obrigatorio", assertThrows(Erros.Validacao.class,
                () -> servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), null)).getMessage());
        assertThrows(Erros.NaoEncontrado.class, () -> servico.vincularFamiliar(IDOSO.id(), IDOSO.id(), 999L));
        assertThrows(Erros.Proibido.class, () -> servico.vincularFamiliar(ADULTO.id(), IDOSO.id(), ADULTO.id()));
        verify(repo, never()).vincularFamiliar(anyLong(), anyLong());
    }

    @Test
    void ct20_semIdentificacaoOuUsuarioInexistente_eNaoAutenticado() {
        // Arrange: ator nulo (sem cabecalho) e ator 999 (inexistente)
        // Act + Assert
        assertEquals("informe o cabecalho X-Usuario-Id", assertThrows(Erros.NaoAutenticado.class,
                () -> servico.listarTransacoes(null, ADULTO.id())).getMessage());
        assertThrows(Erros.NaoAutenticado.class, () -> servico.listarTransacoes(999L, ADULTO.id()));
        verify(repo, never()).listarTransacoes(anyLong());
    }

    @Test
    void ct20_donoInexistente_eNaoEncontrado() {
        // Arrange: ator valido, dono 999 inexistente
        // Act + Assert
        assertThrows(Erros.NaoEncontrado.class, () -> servico.listarTransacoes(ADULTO.id(), 999));
    }

    // ---------- RF-07 ----------

    @Test
    void ct21_aporte_somaAoValorAtualEConclui() {
        // Arrange
        when(repo.buscarMeta(20)).thenReturn(Optional.of(
                new Meta(20, ADULTO.id(), "Reserva", new BigDecimal("100.00"), new BigDecimal("99.99"))));
        when(repo.salvarMeta(any())).thenAnswer(inv -> inv.getArgument(0));
        // Act
        Servico.ResumoMeta resumo = servico.aportar(ADULTO.id(), 20, new BigDecimal("0.01"));
        // Assert
        assertEquals(new BigDecimal("100.00"), resumo.meta().valorAtual());
        assertEquals(100, resumo.percentual());
        assertEquals(StatusMeta.CONCLUIDA, resumo.status());
    }

    @Test
    void ct21_criarMeta_comecaEmZero() {
        // Arrange
        when(repo.salvarMeta(any())).thenAnswer(inv -> inv.getArgument(0));
        // Act
        Servico.ResumoMeta resumo = servico.criarMeta(ADULTO.id(), ADULTO.id(), " Reserva ", new BigDecimal("100.00"));
        // Assert
        assertEquals("Reserva", resumo.meta().descricao());
        assertEquals(0, resumo.percentual());
        assertEquals(StatusMeta.EM_ANDAMENTO, resumo.status());
        assertTrue(resumo.meta().valorAtual().signum() == 0);
    }

    @Test
    void ct21_aporteEmMetaInexistente_eNaoEncontrado() {
        // Arrange
        when(repo.buscarMeta(999)).thenReturn(Optional.empty());
        // Act + Assert
        assertThrows(Erros.NaoEncontrado.class, () -> servico.aportar(ADULTO.id(), 999, BigDecimal.ONE));
        verify(repo, never()).salvarMeta(any());
    }
}
