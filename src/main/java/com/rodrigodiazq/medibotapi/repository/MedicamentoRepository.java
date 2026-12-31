package com.rodrigodiazq.medibotapi.repository;

import com.rodrigodiazq.medibotapi.model.EstadoMedicamento;
import com.rodrigodiazq.medibotapi.model.Medicamento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicamentoRepository extends JpaRepository<Medicamento, Long> {

    List<Medicamento> findByColumnaIdAndEstadoOrderByFilaAsc(Long columnaId, EstadoMedicamento estado);

    @EntityGraph(attributePaths = {"columna", "columna.dispensador"})
    List<Medicamento> findBySessionSessionIdAndEstadoOrderByDispensadoEnDescIdDesc(
            String sessionId,
            EstadoMedicamento estado
    );

    @EntityGraph(attributePaths = {"columna", "columna.dispensador"})
    List<Medicamento> findBySessionSessionIdAndEstado(String sessionId, EstadoMedicamento estado);

    long countBySessionSessionIdAndEstado(String sessionId, EstadoMedicamento estado);
}
