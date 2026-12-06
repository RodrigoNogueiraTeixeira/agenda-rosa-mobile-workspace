package com.agendarosa.repository;

import com.agendarosa.model.HorarioFuncionamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório Spring Data JPA para os horários de funcionamento dos estabelecimentos.
 */
@Repository
public interface HorarioFuncionamentoRepository extends JpaRepository<HorarioFuncionamento, Integer> {

    List<HorarioFuncionamento> findByEmpresaId(Integer empresaId);

    List<HorarioFuncionamento> findByEmpresaIdIn(List<Integer> empresaIds);

    Optional<HorarioFuncionamento> findFirstByEmpresaIdAndDiaSemana(Integer empresaId, Integer diaSemana);
}
