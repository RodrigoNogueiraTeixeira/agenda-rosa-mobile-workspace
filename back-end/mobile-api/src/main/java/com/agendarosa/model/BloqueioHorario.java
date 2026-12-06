package com.agendarosa.model;

import jakarta.persistence.*;
import java.util.Objects;

/**
 * Entidade mapeando a tabela compartilhada 'bloqueios_horarios' no Neon PostgreSQL.
 * Representa bloqueios pontuais de agenda (da loja inteira ou de um profissional específico) cadastrados na gestão web.
 */
@Entity
@Table(name = "bloqueios_horarios")
public class BloqueioHorario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "empresa_id")
    private Integer empresaId;

    @Column(name = "profissional_id")
    private Integer profissionalId;

    @Column(name = "profissional_nome")
    private String profissionalNome;

    @Column(name = "data_bloqueio")
    private String dataBloqueio;

    @Column(name = "horario_inicio")
    private String horarioInicio;

    @Column(name = "horario_fim")
    private String horarioFim;

    private String motivo;

    @Column(name = "criado_em")
    private String criadoEm;

    public BloqueioHorario() {}

    public BloqueioHorario(
            Integer id,
            Integer empresaId,
            Integer profissionalId,
            String profissionalNome,
            String dataBloqueio,
            String horarioInicio,
            String horarioFim,
            String motivo,
            String criadoEm
    ) {
        this.id = id;
        this.empresaId = empresaId;
        this.profissionalId = profissionalId;
        this.profissionalNome = profissionalNome;
        this.dataBloqueio = dataBloqueio;
        this.horarioInicio = horarioInicio;
        this.horarioFim = horarioFim;
        this.motivo = motivo;
        this.criadoEm = criadoEm;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(Integer empresaId) {
        this.empresaId = empresaId;
    }

    public Integer getProfissionalId() {
        return profissionalId;
    }

    public void setProfissionalId(Integer profissionalId) {
        this.profissionalId = profissionalId;
    }

    public String getProfissionalNome() {
        return profissionalNome;
    }

    public void setProfissionalNome(String profissionalNome) {
        this.profissionalNome = profissionalNome;
    }

    public String getDataBloqueio() {
        return dataBloqueio;
    }

    public void setDataBloqueio(String dataBloqueio) {
        this.dataBloqueio = dataBloqueio;
    }

    public String getHorarioInicio() {
        return horarioInicio;
    }

    public void setHorarioInicio(String horarioInicio) {
        this.horarioInicio = horarioInicio;
    }

    public String getHorarioFim() {
        return horarioFim;
    }

    public void setHorarioFim(String horarioFim) {
        this.horarioFim = horarioFim;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(String criadoEm) {
        this.criadoEm = criadoEm;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BloqueioHorario that = (BloqueioHorario) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
