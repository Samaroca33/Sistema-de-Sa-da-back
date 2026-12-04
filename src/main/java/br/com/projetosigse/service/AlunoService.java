package br.com.projetosigse.service;

import br.com.projetosigse.dto.AlunoDtos.AlunoRequest;
import br.com.projetosigse.dto.AlunoDtos.AlunoResponse;
import br.com.projetosigse.dto.ChamadaDtos.PatioEvento;
import br.com.projetosigse.exception.RecursoNaoEncontradoException;
import br.com.projetosigse.exception.RegraNegocioException;
import br.com.projetosigse.model.Aluno;
import br.com.projetosigse.model.CartaoRfid;
import br.com.projetosigse.model.TipoCartao;
import br.com.projetosigse.model.StatusChamada;
import br.com.projetosigse.model.Turma;
import br.com.projetosigse.repository.AlunoResponsavelRepository;
import br.com.projetosigse.repository.AlunoRepository;
import br.com.projetosigse.repository.CartaoRfidRepository;
import br.com.projetosigse.repository.ChamadaPatioRepository;
import br.com.projetosigse.repository.EventoAcessoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class AlunoService {

    private final AlunoRepository alunoRepository;
    private final TurmaService turmaService;
    private final CartaoRfidRepository cartaoRfidRepository;
    private final AlunoResponsavelRepository alunoResponsavelRepository;
    private final ChamadaPatioRepository chamadaPatioRepository;
    private final EventoAcessoRepository eventoAcessoRepository;
    private final PatioNotificador patioNotificador;
    private final FotoStorageService fotoStorageService;

    public AlunoService(
            AlunoRepository alunoRepository,
            TurmaService turmaService,
            CartaoRfidRepository cartaoRfidRepository,
            AlunoResponsavelRepository alunoResponsavelRepository,
            ChamadaPatioRepository chamadaPatioRepository,
            EventoAcessoRepository eventoAcessoRepository,
            PatioNotificador patioNotificador,
            FotoStorageService fotoStorageService
    ) {
        this.alunoRepository = alunoRepository;
        this.turmaService = turmaService;
        this.cartaoRfidRepository = cartaoRfidRepository;
        this.alunoResponsavelRepository = alunoResponsavelRepository;
        this.chamadaPatioRepository = chamadaPatioRepository;
        this.eventoAcessoRepository = eventoAcessoRepository;
        this.patioNotificador = patioNotificador;
        this.fotoStorageService = fotoStorageService;
    }

    /**
     * Cadastro feito pela API: exige pelo menos 1 cartão RFID ({@code cartaoUid}).
     * O segundo cartão ({@code cartaoUid2}) é opcional.
     */
    @Transactional
    public AlunoResponse criarComCartaoObrigatorio(AlunoRequest request) {
        if (request.getCartaoUid() == null || request.getCartaoUid().isBlank()) {
            throw new RegraNegocioException(
                    "O aluno precisa de pelo menos 1 cartão RFID (cartaoUid). O segundo cartão (cartaoUid2) é opcional.");
        }
        return criar(request);
    }

    /**
     * Cria o aluno e, se informados, seus cartões RFID na mesma transação
     * (se algum UID for inválido ou duplicado, nada é gravado).
     */
    @Transactional
    public AlunoResponse criar(AlunoRequest request) {
        Aluno aluno = new Aluno();
        aplicar(aluno, request);
        List<String> uids = uidsDosCartoes(request);
        validarUidsNovos(uids);
        Aluno salvo = alunoRepository.save(aluno);
        for (String uid : uids) {
            CartaoRfid cartao = new CartaoRfid();
            cartao.setUid(uid);
            cartao.setTipo(TipoCartao.ALUNO);
            cartao.setAtivo(true);
            cartao.setAluno(salvo);
            cartaoRfidRepository.save(cartao);
        }
        return AlunoResponse.from(salvo);
    }

    private List<String> uidsDosCartoes(AlunoRequest request) {
        String uid1 = request.getCartaoUid() == null ? "" : request.getCartaoUid().trim();
        String uid2 = request.getCartaoUid2() == null ? "" : request.getCartaoUid2().trim();
        if (uid1.isEmpty() && !uid2.isEmpty()) {
            throw new RegraNegocioException("Informe o cartão principal (cartaoUid) antes do segundo cartão (cartaoUid2).");
        }
        if (uid1.isEmpty()) {
            return List.of();
        }
        if (uid2.isEmpty()) {
            return List.of(uid1.toUpperCase());
        }
        if (uid1.equalsIgnoreCase(uid2)) {
            throw new RegraNegocioException("Os dois cartões do aluno precisam ter UIDs diferentes.");
        }
        return List.of(uid1.toUpperCase(), uid2.toUpperCase());
    }

    private void validarUidsNovos(List<String> uids) {
        for (String uid : uids) {
            cartaoRfidRepository.findByUidIgnoreCase(uid).ifPresent(c -> {
                throw new RegraNegocioException("UID já cadastrado: " + uid);
            });
        }
    }

    @Transactional(readOnly = true)
    public List<AlunoResponse> listar() {
        return alunoRepository.findByAtivoTrue().stream().map(AlunoResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AlunoResponse> listarInativos() {
        return alunoRepository.findByAtivoFalse().stream().map(AlunoResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AlunoResponse buscar(Long id) {
        Aluno aluno = alunoRepository.findByIdAndAtivoTrue(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno ativo não encontrado: " + id));
        return AlunoResponse.from(aluno);
    }

    @Transactional
    public AlunoResponse atualizar(Long id, AlunoRequest request) {
        Aluno aluno = obter(id);
        aplicarAtualizacao(aluno, request);
        return AlunoResponse.from(alunoRepository.save(aluno));
    }

    @Transactional
    public AlunoResponse ativar(Long id) {
        Aluno aluno = obter(id);
        aluno.setAtivo(true);
        return AlunoResponse.from(alunoRepository.save(aluno));
    }

    @Transactional
    public AlunoResponse receberFoto(Long id, MultipartFile foto) {
        Aluno aluno = obter(id);
        aluno.setFotoUrl(fotoStorageService.salvar(foto));
        return AlunoResponse.from(alunoRepository.save(aluno));
    }

    @Transactional
    public AlunoResponse removerFoto(Long id) {
        Aluno aluno = obter(id);
        aluno.setFotoUrl(null);
        return AlunoResponse.from(alunoRepository.save(aluno));
    }

    @Transactional
    public void desativar(Long id) {
        Aluno aluno = obter(id);
        aluno.setAtivo(false);
        alunoRepository.save(aluno);
    }

    @Transactional
    public void excluirPermanentemente(Long id) {
        Aluno aluno = obter(id);
        List<PatioEvento> eventosRemocao = chamadaPatioRepository.findByAlunoId(id).stream()
                .filter(chamada -> chamada.getStatus() == StatusChamada.AGUARDANDO)
                .map(PatioEvento::remover)
                .toList();
        chamadaPatioRepository.deleteByAlunoId(id);
        eventoAcessoRepository.deleteByAlunoId(id);
        cartaoRfidRepository.deleteByAlunoId(id);
        alunoResponsavelRepository.deleteByAlunoId(id);
        alunoRepository.delete(aluno);
        if (!eventosRemocao.isEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eventosRemocao.forEach(patioNotificador::publicar);
                }
            });
        }
    }

    public Aluno obter(Long id) {
        return alunoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado: " + id));
    }

    public Aluno obterPorMatricula(String matricula) {
        return alunoRepository.findByMatriculaAndAtivoTrue(matricula)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno ativo não encontrado para matrícula: " + matricula));
    }

    private void aplicar(Aluno aluno, AlunoRequest request) {
        aluno.setNome(request.getNome());
        aluno.setMatricula(request.getMatricula());
        aluno.setEmail(request.getEmail());
        aluno.setCpf(request.getCpf());
        aluno.setDataNascimento(request.getDataNascimento());
        aluno.setFotoUrl(request.getFotoUrl());
        aluno.setAtivo(request.getAtivo() == null || request.getAtivo());
        if (request.getTurmaId() != null) {
            aplicarTurma(aluno, request.getTurmaId());
        } else {
            aluno.setSerie(request.getSerie());
            aluno.setTurma(request.getTurma());
        }
        aluno.setResponsavelNome(request.getResponsavelNome());
        aluno.setResponsavelParentesco(request.getResponsavelParentesco());
        aluno.setResponsavelTelefone(request.getResponsavelTelefone());
        aluno.setKeyword(request.getKeyword());
        aluno.setUtilizaVan(Boolean.TRUE.equals(request.getUtilizaVan()));
        aluno.setMotoristaVanId(request.getMotoristaVanId());
    }

    private void aplicarAtualizacao(Aluno aluno, AlunoRequest request) {
        if (request.getNome() != null) {
            if (request.getNome().isBlank()) {
                throw new RegraNegocioException("Nome não pode estar vazio.");
            }
            aluno.setNome(request.getNome());
        }
        if (request.getMatricula() != null) {
            if (request.getMatricula().isBlank()) {
                throw new RegraNegocioException("Matrícula não pode estar vazia.");
            }
            aluno.setMatricula(request.getMatricula());
        }
        if (request.getEmail() != null) {
            aluno.setEmail(request.getEmail());
        }
        if (request.getCpf() != null) {
            aluno.setCpf(request.getCpf());
        }
        if (request.getDataNascimento() != null) {
            aluno.setDataNascimento(request.getDataNascimento());
        }
        if (request.fotoUrlInformada()) {
            aluno.setFotoUrl(request.getFotoUrl() == null || request.getFotoUrl().isBlank()
                    ? null
                    : request.getFotoUrl());
        }
        if (request.getAtivo() != null) {
            aluno.setAtivo(request.getAtivo());
        }
        if (request.turmaIdInformada()) {
            if (request.getTurmaId() == null) {
                aluno.setTurmaCadastro(null);
                aluno.setSerie(request.getSerie());
                aluno.setTurma(request.getTurma());
            } else {
                aplicarTurma(aluno, request.getTurmaId());
            }
        } else if (request.getSerie() != null || request.getTurma() != null) {
            aluno.setTurmaCadastro(null);
            if (request.getSerie() != null) {
                aluno.setSerie(request.getSerie());
            }
            if (request.getTurma() != null) {
                aluno.setTurma(request.getTurma());
            }
        }
        if (request.getResponsavelNome() != null) {
            aluno.setResponsavelNome(request.getResponsavelNome());
        }
        if (request.getResponsavelParentesco() != null) {
            aluno.setResponsavelParentesco(request.getResponsavelParentesco());
        }
        if (request.getResponsavelTelefone() != null) {
            aluno.setResponsavelTelefone(request.getResponsavelTelefone());
        }
        if (request.getKeyword() != null) {
            aluno.setKeyword(request.getKeyword());
        }
        if (request.getUtilizaVan() != null) {
            aluno.setUtilizaVan(request.getUtilizaVan());
            if (!request.getUtilizaVan()) {
                aluno.setMotoristaVanId(null);
            }
        }
        if (request.getMotoristaVanId() != null) {
            aluno.setMotoristaVanId(request.getMotoristaVanId());
        }
    }

    private void aplicarTurma(Aluno aluno, Long turmaId) {
        Turma turma = turmaService.obter(turmaId);
        aluno.setTurmaCadastro(turma);
        aluno.setTurma(turma.getNome());
        aluno.setSerie(turma.getSerie());
    }
}
