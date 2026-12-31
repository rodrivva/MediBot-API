package com.rodrigodiazq.medibotapi.config;

import com.rodrigodiazq.medibotapi.service.FarmaciaService;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MediBotSessionCleanupListener implements HttpSessionListener {

    private final FarmaciaService farmaciaService;

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        String sessionId = se.getSession().getId();
        log.debug("Sesión HTTP expirada ({}); limpiando estado MediBot en H2", sessionId);
        farmaciaService.eliminarSesion(sessionId);
    }
}
