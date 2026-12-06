package com.agendarosa.model;

import jakarta.persistence.*;
import java.util.Objects;

/**
 * Entidade mapeando a tabela compartilhada 'horarios_funcionamento' no Neon PostgreSQL.
 * Controla os dias e horários de abertura, fechamento e intervalo de cada empresa (gestão web).
 */
@Entity
@Table(name = "horarios_funcionamento")
public class HorarioFuncionamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "empresa_id")
    private Integer empresaId;

    @Column(name = "dia_semana")
    private Integer diaSemana;

    private Integer abre;

    @Column(name = "horario_abertura")
    private String horarioAbertura;

    @Column(name = "horario_fechamento")
    private String horarioFechamento;

    @Column(name = "intervalo_inicio")
    private String intervaloInicio;

    @Column(name = "intervalo_fim")
    private String intervaloFim;

    public HorarioFuncionamento() {}

    public HorarioFuncionamento(
            Integer id,
            Integer empresaId,
            Integer diaSemana,
            Integer abre,
            String horarioAbertura,
            String horarioFechamento,
            String intervaloInicio,
            String intervaloFim
    ) {
        this.id = id;
        this.empresaId = empresaId;
        this.diaSemana = diaSemana;
        this.abre = abre;
        this.horarioAbertura = horarioAbertura;
        this.horarioFechamento = horarioFechamento;
        this.intervaloInicio = intervaloInicio;
        this.intervaloFim = intervaloFim;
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

    public Integer getDiaSemana() {
        return diaSemana;
    }

    public void setDiaSemana(Integer diaSemana) {
        this.diaSemana = diaSemana;
    }

    public Integer getAbre() {
        return abre;
    }

    public void setAbre(Integer abre) {
        this.abre = abre;
    }

    public String getHorarioAbertura() {
        return horarioAbertura;
    }

    public void setHorarioAbertura(String horarioAbertura) {
        this.horarioAbertura = horarioAbertura;
    }

    public String getHorarioFechamento() {
        return horarioFechamento;
    }

    public void setHorarioFechamento(String horarioFechamento) {
        this.horarioFechamento = horarioFechamento;
    }

    public String getIntervaloInicio() {
        return intervaloInicio;
    }

    public void setIntervaloInicio(String intervaloInicio) {
        this.intervaloInicio = intervaloInicio;
    }

    public String getIntervaloFim() {
        return intervaloFim;
    }

    public void setIntervaloFim(String intervaloFim) {
        this.intervaloFim = intervaloFim;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        HorarioFuncionamento that = (HorarioFuncionamento) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
