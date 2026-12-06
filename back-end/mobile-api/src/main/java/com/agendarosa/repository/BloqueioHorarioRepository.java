package com.agendarosa.repository;

import com.agendarosa.model.BloqueioHorario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositório Spring Data JPA para bloqueios pontuais de agenda (loja inteira ou profissional).
 */
@Repository
public interface BloqueioHorarioRepository extends JpaRepository<BloqueioHorario, Integer> {

    List<BloqueioHorario> findByEmpresaIdAndDataBloqueio(Integer empresaId, String dataBloqueio);
}
