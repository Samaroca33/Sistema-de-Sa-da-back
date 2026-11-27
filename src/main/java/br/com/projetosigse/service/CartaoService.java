package br.com.projetosigse.service;

import br.com.projetosigse.dto.CartaoDtos.CartaoRequest;
import br.com.projetosigse.dto.CartaoDtos.CartaoResponse;
import br.com.projetosigse.exception.RecursoNaoEncontradoException;
import br.com.projetosigse.exception.RegraNegocioException;
import br.com.projetosigse.model.CartaoRfid;
import br.com.projetosigse.model.TipoCartao;
import br.com.projetosigse.repository.CartaoRfidRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CartaoService {

    /** Quantidade máxima de cartões RFID que um aluno pode ter (somente 1 é obrigatório). */
    public static final int MAX_CARTOES_POR_ALUNO = 2;

    private final CartaoRfidRepository cartaoRfidRepository;
    private final AlunoService alunoService;
    private final ResponsavelService responsavelService;

    public CartaoService(
            CartaoRfidRepository cartaoRfidRepository,
            AlunoService alunoService,
            ResponsavelService responsavelService
    ) {
        this.cartaoRfidRepository = cartaoRfidRepository;
        this.alunoService = alunoService;
        this.responsavelService = responsavelService;
    }

    @Transactional
    public CartaoResponse criar(CartaoRequest request) {
        cartaoRfidRepository.findByUidIgnoreCase(request.uid().trim()).ifPresent(c -> {
            throw new RegraNegocioException("UID já cadastrado.");
        });
        CartaoRfid cartao = new CartaoRfid();
        aplicar(cartao, request);
        if (cartao.getTipo() == TipoCartao.ALUNO) {
            validarLimiteDeCartoes(cartao.getAluno().getId(), null);
        }
        return CartaoResponse.from(cartaoRfidRepository.save(cartao));
    }

    @Transactional(readOnly = true)
    public List<CartaoResponse> listar() {
        return cartaoRfidRepository.findAll().stream().map(CartaoResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CartaoResponse buscar(Long id) {
        return CartaoResponse.from(obter(id));
    }

    @Transactional
    public CartaoResponse atualizar(Long id, CartaoRequest request) {
        CartaoRfid cartao = obter(id);
        // Estado ANTES da alteração: serve para saber se o aluno de origem perde um cartão.
        Long alunoOriginalId = cartao.getAluno() != null ? cartao.getAluno().getId() : null;
        boolean estavaAtivoComoAluno = alunoOriginalId != null && cartao.isAtivo();

        aplicarAtualizacao(cartao, request);

        boolean continuaAtivoNoMesmoAluno = cartao.isAtivo()
                && cartao.getTipo() == TipoCartao.ALUNO
                && cartao.getAluno() != null
                && alunoOriginalId != null
                && alunoOriginalId.equals(cartao.getAluno().getId());

        // Cartão passou a pertencer a outro aluno: respeita o limite do aluno de destino.
        if (cartao.getTipo() == TipoCartao.ALUNO && cartao.getAluno() != null
                && !cartao.getAluno().getId().equals(alunoOriginalId)) {
            validarLimiteDeCartoes(cartao.getAluno().getId(), cartao.getId());
        }
        // O aluno de origem não pode ficar sem nenhum cartão ativo.
        if (estavaAtivoComoAluno && !continuaAtivoNoMesmoAluno) {
            garantirQueRestaOutroCartaoAtivo(alunoOriginalId, cartao.getId());
        }
        return CartaoResponse.from(cartaoRfidRepository.save(cartao));
    }

    @Transactional
    public void excluir(Long id) {
        CartaoRfid cartao = obter(id);
        if (cartao.getTipo() == TipoCartao.ALUNO && cartao.getAluno() != null && cartao.isAtivo()) {
            garantirQueRestaOutroCartaoAtivo(cartao.getAluno().getId(), cartao.getId());
        }
        cartaoRfidRepository.delete(cartao);
    }

    public CartaoRfid obterPorUid(String uid) {
        return cartaoRfidRepository.findByUidIgnoreCase(uid.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cartão RFID não encontrado: " + uid));
    }

    /** Um aluno pode ter no máximo {@value #MAX_CARTOES_POR_ALUNO} cartões RFID. */
    private void validarLimiteDeCartoes(Long alunoId, Long cartaoIgnorado) {
        // Ignora o próprio cartão (já pode estar "movido" na sessão JPA ao validar uma atualização).
        long existentes = cartaoRfidRepository.findByAlunoId(alunoId).stream()
                .filter(c -> cartaoIgnorado == null || !c.getId().equals(cartaoIgnorado))
                .count();
        if (existentes >= MAX_CARTOES_POR_ALUNO) {
            throw new RegraNegocioException(
                    "O aluno já possui " + MAX_CARTOES_POR_ALUNO
                            + " cartões RFID. Remova um deles para cadastrar outro.");
        }
    }

    /** Pelo menos 1 cartão ativo é obrigatório: impede remover/desativar o último. */
    private void garantirQueRestaOutroCartaoAtivo(Long alunoId, Long cartaoQueSai) {
        long outrosAtivos = cartaoRfidRepository.findByAlunoId(alunoId).stream()
                .filter(c -> c.isAtivo() && !c.getId().equals(cartaoQueSai))
                .count();
        if (outrosAtivos == 0) {
            throw new RegraNegocioException(
                    "O aluno precisa de pelo menos 1 cartão RFID ativo. "
                            + "Cadastre outro cartão antes de remover ou desativar este.");
        }
    }

    private CartaoRfid obter(Long id) {
        return cartaoRfidRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cartão não encontrado: " + id));
    }

    private void aplicar(CartaoRfid cartao, CartaoRequest request) {
        cartao.setUid(request.uid().trim().toUpperCase());
        cartao.setTipo(request.tipo());
        cartao.setAtivo(request.ativo() == null || request.ativo());
        if (request.tipo() == TipoCartao.ALUNO) {
            if (request.alunoId() == null) {
                throw new RegraNegocioException("Cartão de aluno precisa de alunoId.");
            }
            cartao.setAluno(alunoService.obter(request.alunoId()));
            cartao.setResponsavel(null);
        } else {
            if (request.responsavelId() == null) {
                throw new RegraNegocioException("Cartão de responsável precisa de responsavelId.");
            }
            cartao.setResponsavel(responsavelService.obter(request.responsavelId()));
            cartao.setAluno(null);
        }
    }

    private void aplicarAtualizacao(CartaoRfid cartao, CartaoRequest request) {
        if (request.uid() != null) {
            if (request.uid().isBlank()) {
                throw new RegraNegocioException("UID não pode estar vazio.");
            }
            String uid = request.uid().trim().toUpperCase();
            cartaoRfidRepository.findByUidIgnoreCase(uid)
                    .filter(outro -> !outro.getId().equals(cartao.getId()))
                    .ifPresent(outro -> {
                        throw new RegraNegocioException("UID já cadastrado.");
                    });
            cartao.setUid(uid);
        }

        if (request.ativo() != null) {
            cartao.setAtivo(request.ativo());
        }

        TipoCartao tipoFinal = request.tipo() != null ? request.tipo() : cartao.getTipo();
        boolean trocouTipo = request.tipo() != null && request.tipo() != cartao.getTipo();

        if (tipoFinal == TipoCartao.ALUNO) {
            if (request.responsavelId() != null) {
                throw new RegraNegocioException("Cartão de aluno não pode receber responsavelId.");
            }
            if (request.alunoId() != null) {
                cartao.setAluno(alunoService.obter(request.alunoId()));
                cartao.setResponsavel(null);
            } else if (trocouTipo) {
                throw new RegraNegocioException("Para alterar o tipo para ALUNO, informe alunoId.");
            }
        } else {
            if (request.alunoId() != null) {
                throw new RegraNegocioException("Cartão de responsável não pode receber alunoId.");
            }
            if (request.responsavelId() != null) {
                cartao.setResponsavel(responsavelService.obter(request.responsavelId()));
                cartao.setAluno(null);
            } else if (trocouTipo) {
                throw new RegraNegocioException("Para alterar o tipo para RESPONSAVEL, informe responsavelId.");
            }
        }

        if (request.tipo() != null) {
            cartao.setTipo(request.tipo());
        }
    }
}
