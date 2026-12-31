package com.rodrigodiazq.medibotapi.repository;

import com.rodrigodiazq.medibotapi.model.ColumnaDispensador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ColumnaDispensadorRepository extends JpaRepository<ColumnaDispensador, Long> {
    List<ColumnaDispensador> findByDispensadorSessionSessionIdAndNombreMedicamentoIgnoreCaseOrderByDispensadorNumeroAscIndiceColumnaAsc(
            String sessionId,
            String nombreMedicamento
    );
}
