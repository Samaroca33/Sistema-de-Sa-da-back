package br.com.projetosigse.config;

import br.com.projetosigse.model.Aluno;
import br.com.projetosigse.model.AlunoResponsavel;
import br.com.projetosigse.model.Responsavel;
import br.com.projetosigse.model.Turma;
import br.com.projetosigse.model.Usuario;
import br.com.projetosigse.repository.AlunoRepository;
import br.com.projetosigse.repository.AlunoResponsavelRepository;
import br.com.projetosigse.repository.ResponsavelRepository;
import br.com.projetosigse.repository.TurmaRepository;
import br.com.projetosigse.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Objects;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner initUsuarios(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            criarUsuarioSeNecessario(usuarioRepository, passwordEncoder, "Administrador", "admin@sigse.com", "admin123", Usuario.Perfil.ADMIN);
            criarUsuarioSeNecessario(usuarioRepository, passwordEncoder, "Portaria", "portaria@sigse.com", "portaria123", Usuario.Perfil.PORTARIA);
            criarUsuarioSeNecessario(usuarioRepository, passwordEncoder, "Inspetora", "inspetora@sigse.com", "inspetora123", Usuario.Perfil.INSPETORA);
            criarUsuarioSeNecessario(usuarioRepository, passwordEncoder, "Televisão", "tv@sigse.com", "tv123", Usuario.Perfil.TELEVISAO);
        };
    }

    @Bean
    CommandLineRunner initDadosBasicos(
            TurmaRepository turmaRepository,
            AlunoRepository alunoRepository,
            ResponsavelRepository responsavelRepository,
            AlunoResponsavelRepository alunoResponsavelRepository) {
        return args -> {
            criarTurmaSeNecessaria(turmaRepository, "1A", 1, "MANHA", 2026);
            criarTurmaSeNecessaria(turmaRepository, "2B", 2, "TARDE", 2026);

            Aluno aluno1 = criarAlunoSeNecessario(alunoRepository, "A2026001", "João Pedro Almeida", "joao.almeida@email.com", "11111111111", LocalDate.of(2015, 5, 12), null);
            Aluno aluno2 = criarAlunoSeNecessario(alunoRepository, "A2026002", "Maria Clara Souza", "maria.souza@email.com", "22222222222", LocalDate.of(2014, 9, 20), null);
            Aluno aluno3 = criarAlunoSeNecessario(alunoRepository, "A2026003", "Pedro Henrique Lima", "pedro.lima@email.com", "33333333333", LocalDate.of(2016, 2, 8), null);

            Responsavel responsavel1 = criarResponsavelSeNecessario(responsavelRepository, "Ana Paula Almeida", "ana.almeida@email.com", "11122233344", "11999990001", "Mae");
            Responsavel responsavel2 = criarResponsavelSeNecessario(responsavelRepository, "Carlos Souza", "carlos.souza@email.com", "22233344455", "11999990002", "Pai");
            Responsavel responsavel3 = criarResponsavelSeNecessario(responsavelRepository, "Fernanda Lima", "fernanda.lima@email.com", "33344455566", "11999990003", "Mae");
            Responsavel responsavel4 = criarResponsavelSeNecessario(responsavelRepository, "Roberto Almeida", "roberto.almeida@email.com", "44455566677", "11999990004", "Pai");

            criarVinculoSeNecessario(alunoResponsavelRepository, aluno1.getId(), responsavel1.getId());
            criarVinculoSeNecessario(alunoResponsavelRepository, aluno1.getId(), responsavel4.getId());
            criarVinculoSeNecessario(alunoResponsavelRepository, aluno2.getId(), responsavel2.getId());
            criarVinculoSeNecessario(alunoResponsavelRepository, aluno3.getId(), responsavel3.getId());
        };
    }

    private void criarUsuarioSeNecessario(UsuarioRepository usuarioRepository,
                                          PasswordEncoder passwordEncoder,
                                          String nome,
                                          String email,
                                          String senha,
                                          Usuario.Perfil perfil) {
        try {
            if (usuarioRepository.findByEmail(email).isEmpty()) {
                Usuario usuario = new Usuario();
                usuario.setNome(nome);
                usuario.setEmail(email);
                usuario.setSenha(passwordEncoder.encode(senha));
                usuario.setPerfil(perfil);
                usuario.setAtivo(true);
                usuarioRepository.save(usuario);
            }
        } catch (DataIntegrityViolationException e) {
            // ignora se o usuário já existir em outro processo
        }
    }

    private void criarTurmaSeNecessaria(TurmaRepository turmaRepository, String nome, Integer serie, String turno, Integer anoLetivo) {
        boolean existe = turmaRepository.findAll().stream()
                .anyMatch(t -> Objects.equals(t.getNome(), nome)
                        && Objects.equals(t.getSerie(), serie)
                        && Objects.equals(t.getTurno(), turno)
                        && Objects.equals(t.getAnoLetivo(), anoLetivo));

        if (!existe) {
            Turma turma = new Turma();
            turma.setNome(nome);
            turma.setSerie(serie);
            turma.setTurno(turno);
            turma.setAnoLetivo(anoLetivo);
            turmaRepository.save(turma);
        }
    }

    private Aluno criarAlunoSeNecessario(AlunoRepository alunoRepository,
                                        String matricula,
                                        String nome,
                                        String email,
                                        String cpf,
                                        LocalDate dataNascimento,
                                        String fotoUrl) {
        Aluno alunoExistente = alunoRepository.findByMatricula(matricula).orElse(null);
        if (alunoExistente == null) {
            alunoExistente = alunoRepository.findByCpf(cpf).orElse(null);
        }
        if (alunoExistente != null) {
            return alunoExistente;
        }

        Aluno aluno = new Aluno();
        aluno.setMatricula(matricula);
        aluno.setNome(nome);
        aluno.setEmail(email);
        aluno.setCpf(cpf);
        aluno.setDataNascimento(dataNascimento);
        aluno.setFotoUrl(fotoUrl);
        aluno.setAtivo(true);
        return alunoRepository.save(aluno);
    }

    private Responsavel criarResponsavelSeNecessario(ResponsavelRepository responsavelRepository,
                                                    String nome,
                                                    String email,
                                                    String cpf,
                                                    String telefone,
                                                    String parentesco) {
        for (Responsavel responsavel : responsavelRepository.findAll()) {
            if (Objects.equals(responsavel.getCpf(), cpf) || Objects.equals(responsavel.getEmail(), email)) {
                return responsavel;
            }
        }

        Responsavel responsavel = new Responsavel();
        responsavel.setNome(nome);
        responsavel.setEmail(email);
        responsavel.setCpf(cpf);
        responsavel.setTelefone(telefone);
        responsavel.setParentesco(parentesco);
        return responsavelRepository.save(responsavel);
    }

    private void criarVinculoSeNecessario(AlunoResponsavelRepository alunoResponsavelRepository, Long alunoId, Long responsavelId) {
        if (alunoId == null || responsavelId == null) {
            return;
        }

        boolean jaExiste = alunoResponsavelRepository.existsByAlunoIdAndResponsavelId(alunoId, responsavelId);
        if (!jaExiste) {
            Aluno aluno = new Aluno();
            aluno.setId(alunoId);

            Responsavel responsavel = new Responsavel();
            responsavel.setId(responsavelId);

            AlunoResponsavel vinculacao = new AlunoResponsavel();
            vinculacao.setAluno(aluno);
            vinculacao.setResponsavel(responsavel);
            alunoResponsavelRepository.save(vinculacao);
        }
    }
}
