package com.rodrigodiazq.medibotapi.repository;

import com.rodrigodiazq.medibotapi.model.MediBotSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MediBotSessionRepository extends JpaRepository<MediBotSession, Long> {
    Optional<MediBotSession> findBySessionId(String sessionId);
}
