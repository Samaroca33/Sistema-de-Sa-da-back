package br.com.projetosigse;

import br.com.projetosigse.dto.AlunoDtos.AlunoRequest;
import br.com.projetosigse.dto.CartaoDtos.CartaoRequest;
import br.com.projetosigse.dto.CartaoDtos.VinculoRequest;
import br.com.projetosigse.dto.ChamadaDtos.ConfirmacaoLeituraRequest;
import br.com.projetosigse.dto.ChamadaDtos.LeituraRequest;
import br.com.projetosigse.dto.ResponsavelDtos.ResponsavelRequest;
import br.com.projetosigse.dto.TurmaDtos.TurmaRequest;
import br.com.projetosigse.exception.RecursoNaoEncontradoException;
import br.com.projetosigse.exception.RegraNegocioException;
import br.com.projetosigse.model.TipoCartao;
import br.com.projetosigse.repository.AlunoResponsavelRepository;
import br.com.projetosigse.repository.AlunoRepository;
import br.com.projetosigse.repository.ChamadaPatioRepository;
import br.com.projetosigse.repository.EventoAcessoRepository;
import br.com.projetosigse.service.AlunoService;
import br.com.projetosigse.service.CartaoService;
import br.com.projetosigse.service.ChamadaService;
import br.com.projetosigse.service.ResponsavelService;
import br.com.projetosigse.service.TurmaService;
import br.com.projetosigse.util.NomePainel;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProjetoSigseApplicationTests {

    @Autowired
    private AlunoService alunoService;

    @Autowired
    private CartaoService cartaoService;

    @Autowired
    private ChamadaService chamadaService;

    @Autowired
    private ResponsavelService responsavelService;

    @Autowired
    private TurmaService turmaService;

    @Autowired
    private AlunoResponsavelRepository alunoResponsavelRepository;

    @Autowired
    private AlunoRepository alunoRepository;

    @Autowired
    private ChamadaPatioRepository chamadaPatioRepository;

    @Autowired
    private EventoAcessoRepository eventoAcessoRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void nomePainelRespeitaLgpd() {
        assertEquals("Lucas S.", NomePainel.formatar("Lucas Silva"));
        assertEquals("Ana", NomePainel.formatar("Ana"));
    }

    @Test
    void atualizarAlunoAlteraSomenteCamposEnviados() {
        String matricula = "M" + UUID.randomUUID().toString().substring(0, 8);
        var criado = alunoService.criar(new AlunoRequest(
                "Nome original", "antigo@example.com", "12345678901",
                LocalDate.of(2015, 1, 2), matricula, "foto.jpg", true, null
        ));

        var atualizado = alunoService.atualizar(criado.id(), new AlunoRequest(
                null, "novo@example.com", null, null, null, null, false, null
        ));

        assertEquals("Nome original", atualizado.nome());
        assertEquals("novo@example.com", atualizado.email());
        assertEquals("12345678901", atualizado.cpf());
        assertEquals(matricula, atualizado.matricula());
        assertEquals("foto.jpg", atualizado.fotoUrl());
        assertEquals(false, atualizado.ativo());
    }

    @Test
    void atualizarAlunoRemoveFotoQuandoFotoUrlEnviadaComoNull() throws Exception {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno com foto", null, null, null,
                "R" + UUID.randomUUID().toString().substring(0, 8), "/uploads/fotos/foto.png", true, null
        ));

        mockMvc.perform(put("/api/alunos/{id}", aluno.id())
                        .contentType("application/json")
                        .content("{\"email\":\"novo@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").value("/uploads/fotos/foto.png"));

        mockMvc.perform(put("/api/alunos/{id}", aluno.id())
                        .contentType("application/json")
                        .content("{\"fotoUrl\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").doesNotExist());

        assertNull(alunoService.buscar(aluno.id()).fotoUrl());
    }

    @Test
    void criarAlunoPersisteDadosDoFormularioComDoisCartoesSemFoto() throws Exception {
        String matricula = "N" + UUID.randomUUID().toString().substring(0, 8);
        String cpf = UUID.randomUUID().toString().replace("-", "").substring(0, 11);
        String uid1 = UUID.randomUUID().toString().replace("-", "");
        String uid2 = UUID.randomUUID().toString().replace("-", "");
        String resposta = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/alunos")
                        .contentType("application/json")
                        .content("""
                                {
                                  "nome": "Aluno completo",
                                  "email": "responsavel@example.com",
                                  "cpf": "%s",
                                  "dataNascimento": "2016-03-12",
                                  "matricula": "%s",
                                  "serie": 5,
                                  "turma": "B",
                                  "responsavelNome": "Maria Silva",
                                  "responsavelParentesco": "Avó",
                                  "responsavelTelefone": "11999999999",
                                  "utilizaVan": true,
                                  "motoristaVanId": "VAN001",
                                  "cartaoUid": "%s",
                                  "cartaoUid2": "%s"
                                }
                                """.formatted(cpf, matricula, uid1, uid2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fotoUrl").doesNotExist())
                .andExpect(jsonPath("$.serie").value(5))
                .andExpect(jsonPath("$.turma").value("B"))
                .andExpect(jsonPath("$.responsavelNome").value("Maria Silva"))
                .andExpect(jsonPath("$.responsavelParentesco").value("Avó"))
                .andExpect(jsonPath("$.responsavelTelefone").value("11999999999"))
                .andExpect(jsonPath("$.utilizaVan").value(true))
                .andExpect(jsonPath("$.motoristaVanId").value("VAN001"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long alunoId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(resposta).get("id").asLong();
        var aluno = alunoService.buscar(alunoId);

        assertNull(aluno.fotoUrl());
        assertEquals(2, cartaoService.listar().stream().filter(cartao -> alunoId.equals(cartao.alunoId())).count());
    }

    @Test
    void criarAlunoSemCartaoPrincipalRetorna422() throws Exception {
        String matricula = "X" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/alunos")
                        .contentType("application/json")
                        .content("""
                                {
                                  "nome": "Aluno sem cartao",
                                  "matricula": "%s"
                                }
                                """.formatted(matricula)))
                .andExpect(status().isUnprocessableEntity());
        assertTrue(alunoRepository.findByMatricula(matricula).isEmpty());
    }

    @Test
    void alunoComUmCartaoPodeNaoTerSegundoEUidDuplicadoNaoGravaNada() throws Exception {
        String uid = UUID.randomUUID().toString().replace("-", "");
        String matricula1 = "U" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/alunos")
                        .contentType("application/json")
                        .content("""
                                {"nome": "Aluno 1 cartao", "matricula": "%s", "cartaoUid": "%s"}
                                """.formatted(matricula1, uid)))
                .andExpect(status().isCreated());

        // Mesmo UID em outro aluno: 422 e o aluno novo não pode ser gravado.
        String matricula2 = "U" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/alunos")
                        .contentType("application/json")
                        .content("""
                                {"nome": "Aluno duplicado", "matricula": "%s", "cartaoUid": "%s"}
                                """.formatted(matricula2, uid)))
                .andExpect(status().isUnprocessableEntity());
        assertTrue(alunoRepository.findByMatricula(matricula2).isEmpty());
    }

    @Test
    void alunoNaoPodeTerMaisDeDoisCartoes() {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno limite", null, null, null,
                "L" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        cartaoService.criar(new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null));
        cartaoService.criar(new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null));

        assertThrows(RegraNegocioException.class, () -> cartaoService.criar(
                new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null)));
    }

    @Test
    void alunoNaoPodeFicarSemNenhumCartaoAtivo() {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno minimo", null, null, null,
                "M" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        var principal = cartaoService.criar(new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null));
        var segundo = cartaoService.criar(new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null));

        // Com 2 cartões, é permitido remover um...
        cartaoService.excluir(segundo.id());

        // ...mas o último cartão ativo não pode ser excluído nem desativado.
        assertThrows(RegraNegocioException.class, () -> cartaoService.excluir(principal.id()));
        assertThrows(RegraNegocioException.class, () -> cartaoService.atualizar(
                principal.id(), new CartaoRequest(null, null, false, null, null)));
        assertTrue(cartaoService.buscar(principal.id()).ativo());
    }

    @Test
    void palavraChaveDoAlunoPodeSerCadastradaConsultadaEAtualizada() throws Exception {
        String matricula = "K" + UUID.randomUUID().toString().substring(0, 8);
        String resposta = mockMvc.perform(post("/api/alunos")
                        .contentType("application/json")
                        .content("""
                                {
                                  "nome": "Aluno com palavra-chave",
                                  "matricula": "%s",
                                  "keyword": "girassol",
                                  "cartaoUid": "%s"
                                }
                                """.formatted(matricula, UUID.randomUUID().toString().replace("-", ""))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.keyword").value("girassol"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long alunoId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(resposta).get("id").asLong();

        mockMvc.perform(get("/api/alunos/{id}", alunoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyword").value("girassol"));

        mockMvc.perform(put("/api/alunos/{id}", alunoId)
                        .contentType("application/json")
                        .content("{\"keyword\":\"lua azul\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyword").value("lua azul"));
    }

    @Test
    void alunoAntigoComUtilizaVanNuloPodeSerCarregado() {
        var alunoCriado = alunoService.criar(new AlunoRequest(
                "Aluno legado", null, null, null,
                "L" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        var alunoLegado = alunoRepository.findById(alunoCriado.id()).orElseThrow();
        alunoLegado.setUtilizaVan(null);
        alunoRepository.saveAndFlush(alunoLegado);

        var carregado = alunoService.buscar(alunoCriado.id());

        assertFalse(carregado.utilizaVan());
    }

    @Test
    void endpointRemoveFotoDoAluno() throws Exception {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno para remover foto", null, null, null,
                "X" + UUID.randomUUID().toString().substring(0, 8), "https://exemplo.com/foto.jpg", true, null
        ));

        mockMvc.perform(delete("/api/alunos/{id}/foto", aluno.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").doesNotExist());

        assertNull(alunoService.buscar(aluno.id()).fotoUrl());
    }

    @Test
    void endpointRecebeFotoAtualizaAlunoEServeArquivo() throws Exception {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno com foto", null, null, null,
                "F" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        ByteArrayOutputStream conteudoImagem = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", conteudoImagem);
        var foto = new MockMultipartFile("foto", "foto.png", "image/png", conteudoImagem.toByteArray());

        String fotoUrl = mockMvc.perform(multipart("/api/alunos/{id}/foto", aluno.id()).file(foto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String caminhoFoto = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(fotoUrl).get("fotoUrl").asText();

        assertEquals(caminhoFoto, alunoService.buscar(aluno.id()).fotoUrl());
        mockMvc.perform(get(caminhoFoto))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));

        Files.deleteIfExists(Path.of("target/test-uploads/fotos")
                .resolve(Path.of(caminhoFoto).getFileName().toString()));
    }

    @Test
    void consultasRetornamAtivosEAlunoInativoPodeSerReativado() {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno inativo", null, null, null,
                "I" + UUID.randomUUID().toString().substring(0, 8), null, false, null
        ));

        assertTrue(alunoService.listar().stream().noneMatch(item -> item.id().equals(aluno.id())));
        assertTrue(alunoService.listarInativos().stream().anyMatch(item -> item.id().equals(aluno.id())));
        assertThrows(RecursoNaoEncontradoException.class, () -> alunoService.buscar(aluno.id()));

        var reativado = alunoService.ativar(aluno.id());

        assertTrue(reativado.ativo());
        assertTrue(alunoService.listar().stream().anyMatch(item -> item.id().equals(aluno.id())));
    }

    @Test
    void atualizarResponsavelAlteraSomenteCamposEnviados() {
        var criado = responsavelService.criar(new ResponsavelRequest(
                "Nome original", "antigo@example.com", null,
                LocalDate.of(1980, 1, 2), "11999999999", "MAE"
        ));

        var atualizado = responsavelService.atualizar(criado.id(), new ResponsavelRequest(
                null, null, null, null, "11888888888", null
        ));

        assertEquals("Nome original", atualizado.nome());
        assertEquals("antigo@example.com", atualizado.email());
        assertEquals(LocalDate.of(1980, 1, 2), atualizado.dataNascimento());
        assertEquals("11888888888", atualizado.telefone());
        assertEquals("MAE", atualizado.parentesco());
    }

    @Test
    void atualizarTurmaAlteraSomenteCamposEnviados() {
        var criado = turmaService.criar(new TurmaRequest("Turma original", 3, "TARDE", 2026));

        var atualizado = turmaService.atualizar(criado.id(), new TurmaRequest(null, null, "MANHA", null));

        assertEquals("Turma original", atualizado.nome());
        assertEquals(3, atualizado.serie());
        assertEquals("MANHA", atualizado.turno());
        assertEquals(2026, atualizado.anoLetivo());
    }

    @Test
    void alunoPersisteTurmaEAnoLetivoAssociados() {
        var turma = turmaService.criar(new TurmaRequest("Turma persistida", 4, "MANHA", 2027));
        var request = new AlunoRequest(
                "Aluno da turma", null, null, null,
                "T" + UUID.randomUUID().toString().substring(0, 8), null, true, turma.id()
        );

        var criado = alunoService.criar(request);
        var persistido = alunoRepository.findById(criado.id()).orElseThrow();

        assertEquals(turma.id(), criado.turmaId());
        assertEquals(2027, criado.anoLetivo());
        assertEquals(turma.id(), persistido.getTurmaCadastro().getId());
        assertEquals("Turma persistida", persistido.getTurma());
        assertEquals(4, persistido.getSerie());
        assertThrows(RegraNegocioException.class, () -> turmaService.excluir(turma.id()));

        var novaTurma = turmaService.criar(new TurmaRequest("Turma atualizada", 5, "TARDE", 2028));
        var atualizacao = new AlunoRequest();
        atualizacao.setTurmaId(novaTurma.id());
        var atualizado = alunoService.atualizar(criado.id(), atualizacao);

        assertEquals(novaTurma.id(), atualizado.turmaId());
        assertEquals(2028, atualizado.anoLetivo());
        assertEquals("Turma atualizada", atualizado.turma());
        assertEquals(5, atualizado.serie());
    }

    @Test
    void atualizarCartaoAlteraSomenteCamposEnviados() {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno", null, null, null,
                "C" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        String uid = UUID.randomUUID().toString().replace("-", "");
        var criado = cartaoService.criar(new CartaoRequest(uid, TipoCartao.ALUNO, true, aluno.id(), null));
        // Segundo cartão: o aluno não pode ficar sem nenhum cartão ativo ao desativar o primeiro.
        cartaoService.criar(new CartaoRequest(UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null));

        var atualizado = cartaoService.atualizar(criado.id(), new CartaoRequest(
                null, null, false, null, null
        ));

        assertEquals(uid.toUpperCase(), atualizado.uid());
        assertEquals(TipoCartao.ALUNO, atualizado.tipo());
        assertEquals(aluno.id(), atualizado.alunoId());
        assertEquals(false, atualizado.ativo());
    }

    @Test
    void responsavelRecebeFotoEChamadaSoAconteceAposConfirmacao() {
        String matricula = "M" + UUID.randomUUID().toString().substring(0, 8);
        var aluno = alunoService.criar(new AlunoRequest(
                "Filho Teste", null, null, null, matricula, "https://exemplo.com/foto.jpg", true, null
        ));
        var responsavel = responsavelService.criar(new ResponsavelRequest(
                "Responsavel Teste", null, null, null, null, null
        ));
        responsavelService.vincularAluno(new VinculoRequest(aluno.id(), responsavel.id()));
        String uid = UUID.randomUUID().toString().replace("-", "");
        cartaoService.criar(new CartaoRequest(uid, TipoCartao.RESPONSAVEL, true, null, responsavel.id()));

        var leitura = chamadaService.processarLeitura(new LeituraRequest(uid, "PORTARIA"));

        assertTrue(leitura.confirmacaoNecessaria());
        assertEquals(1, leitura.alunos().size());
        assertEquals(aluno.id(), leitura.alunos().getFirst().alunoId());
        assertEquals("https://exemplo.com/foto.jpg", leitura.alunos().getFirst().fotoUrl());
        assertNull(leitura.chamada());
        assertFalse(chamadaService.filaAtiva().stream().anyMatch(c -> c.alunoId().equals(aluno.id())));

        var chamada = chamadaService.confirmarLeitura(new ConfirmacaoLeituraRequest(uid, aluno.id()));

        assertEquals(aluno.id(), chamada.alunoId());
        assertTrue(chamadaService.filaAtiva().stream().anyMatch(c -> c.alunoId().equals(aluno.id())));
    }

    @Test
    void identificarCartaoDeAlunoNaoCriaChamadaNemEvento() throws Exception {
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno para chamada manual", null, null, null,
                "M" + UUID.randomUUID().toString().substring(0, 8),
                "https://exemplo.com/aluno.jpg", true, null
        ));
        var alunoEntidade = alunoRepository.findById(aluno.id()).orElseThrow();
        alunoEntidade.setKeyword("girassol");
        alunoRepository.save(alunoEntidade);
        String uid = UUID.randomUUID().toString().replace("-", "");
        cartaoService.criar(new CartaoRequest(uid, TipoCartao.ALUNO, true, aluno.id(), null));

        mockMvc.perform(get("/api/cartoes/identificar").param("uid", uid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacaoNecessaria").value(false))
                .andExpect(jsonPath("$.alunos").isEmpty())
                .andExpect(jsonPath("$.chamada").doesNotExist())
                .andExpect(jsonPath("$.aluno.alunoId").value(aluno.id()))
                .andExpect(jsonPath("$.aluno.nome").value("Aluno para chamada manual"))
                .andExpect(jsonPath("$.aluno.fotoUrl").value("https://exemplo.com/aluno.jpg"));

        assertFalse(chamadaPatioRepository.existsByAlunoId(aluno.id()));
        assertTrue(eventoAcessoRepository.findByAlunoIdOrderByHorarioDesc(aluno.id()).isEmpty());

        mockMvc.perform(post("/api/chamadas/manual")
                        .contentType("application/json")
                        .content("""
                                {"alunoId":%d,"responsavelBusca":"Maria Silva","palavraChave":"errada"}
                                """.formatted(aluno.id())))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/chamadas/manual")
                        .contentType("application/json")
                        .content("""
                                {"alunoId":%d,"responsavelBusca":"Maria Silva","palavraChave":"GIRASSOL"}
                                """.formatted(aluno.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alunoId").value(aluno.id()))
                .andExpect(jsonPath("$.origem").value("MANUAL"));

        assertEquals(
                "Maria Silva",
                eventoAcessoRepository.findByAlunoIdOrderByHorarioDesc(aluno.id()).getFirst().getResponsavelBusca()
        );
    }

    @Test
    void identificarCartaoDeResponsavelRetornaFilhosSemCriarChamada() throws Exception {
        var aluno = alunoService.criar(new AlunoRequest(
                "Filho identificado", null, null, null,
                "R" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        var responsavel = responsavelService.criar(new ResponsavelRequest(
                "Responsável identificado", null, null, null, null, null
        ));
        responsavelService.vincularAluno(new VinculoRequest(aluno.id(), responsavel.id()));
        String uid = UUID.randomUUID().toString().replace("-", "");
        cartaoService.criar(new CartaoRequest(uid, TipoCartao.RESPONSAVEL, true, null, responsavel.id()));

        mockMvc.perform(get("/api/cartoes/identificar").param("uid", uid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmacaoNecessaria").value(true))
                .andExpect(jsonPath("$.alunos[0].alunoId").value(aluno.id()))
                .andExpect(jsonPath("$.aluno").doesNotExist())
                .andExpect(jsonPath("$.chamada").doesNotExist());

        assertFalse(chamadaPatioRepository.existsByAlunoId(aluno.id()));
        assertTrue(eventoAcessoRepository.findByAlunoIdOrderByHorarioDesc(aluno.id()).isEmpty());
    }

    @Test
    void excluirPermanentementeApagaCadastroCartoesEVinculos() {
        String matricula = "D" + UUID.randomUUID().toString().substring(0, 8);
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno para excluir", null, null, null, matricula, null, true, null
        ));
        var responsavel = responsavelService.criar(new ResponsavelRequest(
                "Responsavel vinculado", null, null, null, null, null
        ));
        responsavelService.vincularAluno(new VinculoRequest(aluno.id(), responsavel.id()));
        var cartao = cartaoService.criar(new CartaoRequest(
                UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null
        ));

        alunoService.excluirPermanentemente(aluno.id());

        assertThrows(RecursoNaoEncontradoException.class, () -> alunoService.buscar(aluno.id()));
        assertThrows(RecursoNaoEncontradoException.class, () -> cartaoService.buscar(cartao.id()));
        assertTrue(alunoResponsavelRepository.findByAlunoId(aluno.id()).isEmpty());
    }

    @Test
    void excluirResponsavelRemoveCartoesEVinculos() {
        String matricula = "V" + UUID.randomUUID().toString().substring(0, 8);
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno vinculado", null, null, null, matricula, null, true, null
        ));
        var responsavel = responsavelService.criar(new ResponsavelRequest(
                "Responsavel para excluir", null, null, null, null, null
        ));
        responsavelService.vincularAluno(new VinculoRequest(aluno.id(), responsavel.id()));
        String uid = UUID.randomUUID().toString();
        var cartao = cartaoService.criar(new CartaoRequest(
                uid, TipoCartao.RESPONSAVEL, true, null, responsavel.id()
        ));

        responsavelService.excluir(responsavel.id());

        assertThrows(RecursoNaoEncontradoException.class, () -> responsavelService.buscar(responsavel.id()));
        assertThrows(RecursoNaoEncontradoException.class, () -> cartaoService.buscar(cartao.id()));
        assertEquals(aluno.id(), alunoService.buscar(aluno.id()).id());
    }

    @Test
    void excluirCartaoETurma() {
        String matricula = "T" + UUID.randomUUID().toString().substring(0, 8);
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno para cartao", null, null, null, matricula, null, true, null
        ));
        var cartao = cartaoService.criar(new CartaoRequest(
                UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null
        ));
        // Segundo cartão: o último cartão ativo do aluno não pode ser excluído.
        cartaoService.criar(new CartaoRequest(
                UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null
        ));
        var turma = turmaService.criar(new TurmaRequest("Turma para excluir", 4, "MANHA", 2026));

        cartaoService.excluir(cartao.id());
        turmaService.excluir(turma.id());

        assertThrows(RecursoNaoEncontradoException.class, () -> cartaoService.buscar(cartao.id()));
        assertThrows(RecursoNaoEncontradoException.class, () -> turmaService.buscar(turma.id()));
    }

    @Test
    void excluirAlunoComHistoricoApagaChamadasEEventos() {
        String uid = UUID.randomUUID().toString().replace("-", "");
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno com historico", null, null, null,
                "H" + UUID.randomUUID().toString().substring(0, 8), null, true, null
        ));
        cartaoService.criar(new CartaoRequest(uid, TipoCartao.ALUNO, true, aluno.id(), null));
        chamadaService.processarLeitura(new LeituraRequest(uid, "PORTARIA"));

        alunoService.excluirPermanentemente(aluno.id());

        assertFalse(chamadaPatioRepository.existsByAlunoId(aluno.id()));
        assertFalse(eventoAcessoRepository.existsByAlunoId(aluno.id()));
        assertFalse(chamadaService.filaAtiva().stream().anyMatch(chamada -> chamada.alunoId().equals(aluno.id())));
        assertThrows(RecursoNaoEncontradoException.class, () -> alunoService.buscar(aluno.id()));
    }

    @Test
    void desativarAlunoPreservaDadosParaReativacao() {
        String matricula = "S" + UUID.randomUUID().toString().substring(0, 8);
        var aluno = alunoService.criar(new AlunoRequest(
                "Aluno para desativar", null, null, null, matricula, null, true, null
        ));
        var responsavel = responsavelService.criar(new ResponsavelRequest(
                "Responsavel do aluno", null, null, null, null, null
        ));
        responsavelService.vincularAluno(new VinculoRequest(aluno.id(), responsavel.id()));
        var cartao = cartaoService.criar(new CartaoRequest(
                UUID.randomUUID().toString(), TipoCartao.ALUNO, true, aluno.id(), null
        ));
        chamadaService.processarLeitura(new LeituraRequest(cartao.uid(), "PORTARIA"));

        alunoService.desativar(aluno.id());

        assertTrue(alunoService.listarInativos().stream().anyMatch(item -> item.id().equals(aluno.id())));
        assertEquals(cartao.id(), cartaoService.buscar(cartao.id()).id());
        assertEquals(1, alunoResponsavelRepository.findByAlunoId(aluno.id()).size());
        assertTrue(chamadaPatioRepository.existsByAlunoId(aluno.id()));
        assertTrue(eventoAcessoRepository.existsByAlunoId(aluno.id()));

        alunoService.ativar(aluno.id());

        assertTrue(alunoService.listar().stream().anyMatch(item -> item.id().equals(aluno.id())));
        assertTrue(chamadaPatioRepository.existsByAlunoId(aluno.id()));
        assertTrue(eventoAcessoRepository.existsByAlunoId(aluno.id()));
    }
}
