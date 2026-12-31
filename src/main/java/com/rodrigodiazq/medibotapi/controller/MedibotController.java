package com.rodrigodiazq.medibotapi.controller;

import com.rodrigodiazq.medibotapi.dto.*;
import com.rodrigodiazq.medibotapi.service.FarmaciaService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/medibot")
@RequiredArgsConstructor
public class MedibotController {

    private final FarmaciaService farmaciaService;

    @GetMapping("/estado")
    public ResponseEntity<EstadoSesionResponse> obtenerEstado(HttpSession session) {
        return ResponseEntity.ok(farmaciaService.obtenerEstadoSesion(session.getId()));
    }

    @GetMapping("/dispensadores")
    public ResponseEntity<List<DispensadorResponse>> listarDispensadores(HttpSession session) {
        return ResponseEntity.ok(farmaciaService.obtenerDispensadores(session.getId()));
    }

    @GetMapping("/dispensadores/{numero}")
    public ResponseEntity<DispensadorResponse> obtenerDispensador(
            @PathVariable int numero,
            HttpSession session
    ) {
        return ResponseEntity.ok(farmaciaService.obtenerDispensador(session.getId(), numero));
    }

    @PostMapping("/dispensar")
    public ResponseEntity<DispensarResponse> dispensar(
            @Valid @RequestBody DispensarRequest request,
            HttpSession session
    ) {
        return ResponseEntity.ok(farmaciaService.dispensar(session.getId(), request));
    }

    @PostMapping("/reponer")
    public ResponseEntity<List<DispensadorResponse>> reponerTodo(HttpSession session) {
        return ResponseEntity.ok(farmaciaService.reponerTodo(session.getId()));
    }

    @PostMapping("/reponer/{nombre}")
    public ResponseEntity<ReponerMedicamentoResponse> reponerMedicamento(
            @PathVariable String nombre,
            HttpSession session
    ) {
        return ResponseEntity.ok(farmaciaService.reponerMedicamento(session.getId(), nombre));
    }

    @GetMapping("/dispensados")
    public ResponseEntity<List<MedicamentoResponse>> listarDispensados(HttpSession session) {
        return ResponseEntity.ok(farmaciaService.obtenerMedicamentosDispensados(session.getId()));
    }

    @PostMapping("/reset")
    public ResponseEntity<List<DispensadorResponse>> reiniciarSesion(HttpSession session) {
        return ResponseEntity.ok(farmaciaService.reiniciarSesion(session.getId()));
    }
}
