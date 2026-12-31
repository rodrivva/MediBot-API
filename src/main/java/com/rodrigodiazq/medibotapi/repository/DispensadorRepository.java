package com.rodrigodiazq.medibotapi.repository;

import com.rodrigodiazq.medibotapi.model.Dispensador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DispensadorRepository extends JpaRepository<Dispensador, Long> {
    List<Dispensador> findBySessionSessionIdOrderByNumeroAsc(String sessionId);
    Optional<Dispensador> findBySessionSessionIdAndNumero(String sessionId, int numero);
}
