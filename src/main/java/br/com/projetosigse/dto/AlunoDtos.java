package br.com.projetosigse.dto;

import br.com.projetosigse.model.Aluno;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public class AlunoDtos {

    public static class AlunoRequest {
        @NotBlank
        private String nome;
        private String email;
        private String cpf;
        private LocalDate dataNascimento;
        @NotBlank
        private String matricula;
        private String fotoUrl;
        private Boolean ativo;
        private Long turmaId;
        private boolean turmaIdInformada;
        private boolean fotoUrlInformada;
        private Integer serie;
        private String turma;
        private String responsavelNome;
        private String responsavelParentesco;
        private String responsavelTelefone;
        private String keyword;
        private Boolean utilizaVan;
        private String motoristaVanId;
        /** UID do cartão RFID principal. Obrigatório ao cadastrar aluno via API (POST /api/alunos). */
        private String cartaoUid;
        /** UID do segundo cartão RFID. Opcional: o aluno pode ter no máximo 2 cartões. */
        private String cartaoUid2;

        @JsonCreator
        public AlunoRequest() {
        }

        public AlunoRequest(
                String nome,
                String email,
                String cpf,
                LocalDate dataNascimento,
                String matricula,
                String fotoUrl,
                Boolean ativo,
                Long turmaId
        ) {
            this.nome = nome;
            this.email = email;
            this.cpf = cpf;
            this.dataNascimento = dataNascimento;
            this.matricula = matricula;
            this.fotoUrl = fotoUrl;
            this.fotoUrlInformada = fotoUrl != null;
            this.ativo = ativo;
            this.turmaId = turmaId;
            this.turmaIdInformada = turmaId != null;
        }

        public boolean fotoUrlInformada() {
            return fotoUrlInformada;
        }

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getCpf() {
            return cpf;
        }

        public void setCpf(String cpf) {
            this.cpf = cpf;
        }

        public LocalDate getDataNascimento() {
            return dataNascimento;
        }

        public void setDataNascimento(LocalDate dataNascimento) {
            this.dataNascimento = dataNascimento;
        }

        public String getMatricula() {
            return matricula;
        }

        public void setMatricula(String matricula) {
            this.matricula = matricula;
        }

        public String getFotoUrl() {
            return fotoUrl;
        }

        @JsonSetter(value = "fotoUrl", nulls = Nulls.SET)
        public void setFotoUrl(String fotoUrl) {
            this.fotoUrl = fotoUrl;
            this.fotoUrlInformada = true;
        }

        public Boolean getAtivo() {
            return ativo;
        }

        public void setAtivo(Boolean ativo) {
            this.ativo = ativo;
        }

        public Long getTurmaId() {
            return turmaId;
        }

        public void setTurmaId(Long turmaId) {
            this.turmaId = turmaId;
            this.turmaIdInformada = true;
        }

        public boolean turmaIdInformada() {
            return turmaIdInformada;
        }

        public Integer getSerie() {
            return serie;
        }

        public void setSerie(Integer serie) {
            this.serie = serie;
        }

        public String getTurma() {
            return turma;
        }

        public void setTurma(String turma) {
            this.turma = turma;
        }

        public String getResponsavelNome() {
            return responsavelNome;
        }

        public void setResponsavelNome(String responsavelNome) {
            this.responsavelNome = responsavelNome;
        }

        public String getResponsavelParentesco() {
            return responsavelParentesco;
        }

        public void setResponsavelParentesco(String responsavelParentesco) {
            this.responsavelParentesco = responsavelParentesco;
        }

        public String getResponsavelTelefone() {
            return responsavelTelefone;
        }

        public void setResponsavelTelefone(String responsavelTelefone) {
            this.responsavelTelefone = responsavelTelefone;
        }

        public String getKeyword() {
            return keyword;
        }

        public void setKeyword(String keyword) {
            this.keyword = keyword;
        }

        public Boolean getUtilizaVan() {
            return utilizaVan;
        }

        public void setUtilizaVan(Boolean utilizaVan) {
            this.utilizaVan = utilizaVan;
        }

        public String getMotoristaVanId() {
            return motoristaVanId;
        }

        public void setMotoristaVanId(String motoristaVanId) {
            this.motoristaVanId = motoristaVanId;
        }

        public String getCartaoUid() {
            return cartaoUid;
        }

        public void setCartaoUid(String cartaoUid) {
            this.cartaoUid = cartaoUid;
        }

        public String getCartaoUid2() {
            return cartaoUid2;
        }

        public void setCartaoUid2(String cartaoUid2) {
            this.cartaoUid2 = cartaoUid2;
        }
    }

    public record AlunoResponse(
            Long id,
            String nome,
            String email,
            String cpf,
            LocalDate dataNascimento,
            String matricula,
            String fotoUrl,
            boolean ativo,
            Integer serie,
            String turma,
            Long turmaId,
            Integer anoLetivo,
            String responsavelNome,
            String responsavelParentesco,
            String responsavelTelefone,
            String keyword,
            boolean utilizaVan,
            String motoristaVanId
    ) {
        public static AlunoResponse from(Aluno aluno) {
            var turmaCadastro = aluno.getTurmaCadastro();
            return new AlunoResponse(
                    aluno.getId(),
                    aluno.getNome(),
                    aluno.getEmail(),
                    aluno.getCpf(),
                    aluno.getDataNascimento(),
                    aluno.getMatricula(),
                    aluno.getFotoUrl(),
                    aluno.isAtivo(),
                    turmaCadastro == null ? aluno.getSerie() : turmaCadastro.getSerie(),
                    turmaCadastro == null ? aluno.getTurma() : turmaCadastro.getNome(),
                    turmaCadastro == null ? null : turmaCadastro.getId(),
                    turmaCadastro == null ? null : turmaCadastro.getAnoLetivo(),
                    aluno.getResponsavelNome(),
                    aluno.getResponsavelParentesco(),
                    aluno.getResponsavelTelefone(),
                    aluno.getKeyword(),
                    Boolean.TRUE.equals(aluno.isUtilizaVan()),
                    aluno.getMotoristaVanId()
            );
        }
    }
}
