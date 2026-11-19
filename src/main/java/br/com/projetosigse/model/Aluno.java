package br.com.projetosigse.model;

import jakarta.persistence.*;

@Entity
@DiscriminatorValue("A")
public class Aluno extends Pessoa {

    @Column(unique = true, length = 20)
    private String matricula;

    private String fotoUrl;

    private boolean ativo = true;

    private Integer serie;

    private String turma;

    private String responsavelNome;

    private String responsavelParentesco;

    private String responsavelTelefone;

    private Boolean utilizaVan = false;

    private String motoristaVanId;

    public String getMatricula() {
        return matricula;
    }

    public void setMatricula(String matricula) {
        this.matricula = matricula;
    }

    public String getFotoUrl() {
        return fotoUrl;
    }

    public void setFotoUrl(String fotoUrl) {
        this.fotoUrl = fotoUrl;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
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

    public Boolean isUtilizaVan() {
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

}
