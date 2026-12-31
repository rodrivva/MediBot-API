package com.rodrigodiazq.medibotapi.service;

import com.rodrigodiazq.medibotapi.config.MediBotCatalogo;
import com.rodrigodiazq.medibotapi.config.MediBotProperties;
import com.rodrigodiazq.medibotapi.dto.*;
import com.rodrigodiazq.medibotapi.exception.DispensadorNotFoundException;
import com.rodrigodiazq.medibotapi.model.*;
import com.rodrigodiazq.medibotapi.repository.ColumnaDispensadorRepository;
import com.rodrigodiazq.medibotapi.repository.DispensadorRepository;
import com.rodrigodiazq.medibotapi.repository.MediBotSessionRepository;
import com.rodrigodiazq.medibotapi.repository.MedicamentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class FarmaciaService {

    private final MediBotSessionRepository sessionRepository;
    private final DispensadorRepository dispensadorRepository;
    private final ColumnaDispensadorRepository columnaRepository;
    private final MedicamentoRepository medicamentoRepository;
    private final MediBotCatalogo catalogo;
    private final MediBotProperties properties;
    private final TransactionTemplate transactionTemplate;

    private final ConcurrentHashMap<String, Object> sessionLocks = new ConcurrentHashMap<>();

    public EstadoSesionResponse obtenerEstadoSesion(String sessionId) {
        return ejecutarEnSesion(sessionId, () -> {
            MediBotSession session = obtenerOCrearSesionInterna(sessionId);
            int numDispensadores = session.getDispensadores().size();
            int capacidadTotal = numDispensadores * properties.getNumFilas() * properties.getNumColumnas();

            List<Medicamento> enStock = medicamentoRepository.findBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.EN_STOCK
            );
            long totalDispensados = medicamentoRepository.countBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.DISPENSADO
            );

            TreeSet<String> medicamentosPresentes = new TreeSet<>();
            for (Dispensador disp : session.getDispensadores()) {
                for (ColumnaDispensador col : disp.getColumnas()) {
                    if (col.getNombreMedicamento() != null) {
                        medicamentosPresentes.add(col.getNombreMedicamento());
                    }
                }
            }

            Map<String, TreeSet<String>> fabricantesMap = new TreeMap<>();
            for (Medicamento m : enStock) {
                fabricantesMap
                        .computeIfAbsent(m.getNombre(), k -> new TreeSet<>())
                        .add(m.getNombreFarmaceutica());
            }

            Map<String, List<String>> fabricantesPorMedicamento = new LinkedHashMap<>();
            fabricantesMap.forEach((med, fabs) -> fabricantesPorMedicamento.put(med, List.copyOf(fabs)));

            String resumenId = sessionId.length() > 8 ? sessionId.substring(0, 8) : sessionId;

            return new EstadoSesionResponse(
                    resumenId,
                    numDispensadores,
                    enStock.size(),
                    capacidadTotal,
                    totalDispensados,
                    List.copyOf(medicamentosPresentes),
                    fabricantesPorMedicamento
            );
        });
    }

    public List<DispensadorResponse> obtenerDispensadores(String sessionId) {
        return ejecutarEnSesion(sessionId, () -> {
            obtenerOCrearSesionInterna(sessionId);
            List<Dispensador> dispensadores = dispensadorRepository.findBySessionSessionIdOrderByNumeroAsc(sessionId);
            List<Medicamento> enStock = medicamentoRepository.findBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.EN_STOCK
            );
            Map<Long, List<Medicamento>> porColumna = agruparPorColumnaOrdenados(enStock);
            return dispensadores.stream()
                    .map(d -> mapDispensador(d, porColumna))
                    .toList();
        });
    }

    public DispensadorResponse obtenerDispensador(String sessionId, int numero) {
        return ejecutarEnSesion(sessionId, () -> {
            obtenerOCrearSesionInterna(sessionId);
            Dispensador dispensador = dispensadorRepository.findBySessionSessionIdAndNumero(sessionId, numero)
                    .orElseThrow(() -> new DispensadorNotFoundException(numero, properties.getNumDispensadores()));

            List<Medicamento> enStock = medicamentoRepository.findBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.EN_STOCK
            );
            Map<Long, List<Medicamento>> porColumna = agruparPorColumnaOrdenados(enStock);
            return mapDispensador(dispensador, porColumna);
        });
    }

    public List<DispensadorResponse> reponerTodo(String sessionId) {
        return ejecutarEnSesion(sessionId, () -> {
            MediBotSession session = obtenerOCrearSesionInterna(sessionId);
            reponerSesionInterna(session);
            sessionRepository.flush();

            List<Dispensador> dispensadores = dispensadorRepository.findBySessionSessionIdOrderByNumeroAsc(sessionId);
            List<Medicamento> enStock = medicamentoRepository.findBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.EN_STOCK
            );
            Map<Long, List<Medicamento>> porColumna = agruparPorColumnaOrdenados(enStock);
            return dispensadores.stream()
                    .map(d -> mapDispensador(d, porColumna))
                    .toList();
        });
    }

    public ReponerMedicamentoResponse reponerMedicamento(String sessionId, String nombreRaw) {
        if (nombreRaw == null || nombreRaw.isBlank()) {
            throw new IllegalArgumentException("El nombre del medicamento no puede estar vacío.");
        }
        String nombreNormalizado = nombreRaw.trim().toUpperCase(Locale.ROOT);

        return ejecutarEnSesion(sessionId, () -> {
            MediBotSession session = obtenerOCrearSesionInterna(sessionId);
            List<ColumnaDispensador> columnas = columnaRepository
                    .findByDispensadorSessionSessionIdAndNombreMedicamentoIgnoreCaseOrderByDispensadorNumeroAscIndiceColumnaAsc(
                            sessionId, nombreNormalizado
                    );

            if (columnas.isEmpty()) {
                return new ReponerMedicamentoResponse(
                        nombreNormalizado,
                        0,
                        "Ningún dispensador de esta sesión tiene asignado el medicamento " + nombreNormalizado + "."
                );
            }

            int anadidas = 0;
            for (ColumnaDispensador columna : columnas) {
                int numFilas = columna.getDispensador().getNumFilas();
                List<Medicamento> enColumna = medicamentoRepository.findByColumnaIdAndEstadoOrderByFilaAsc(
                        columna.getId(), EstadoMedicamento.EN_STOCK
                );
                if (enColumna.size() < numFilas) {
                    Medicamento nuevo = catalogo.crearUnidadAleatoria(
                            columna.getNombreMedicamento(), session, columna, enColumna.size()
                    );
                    medicamentoRepository.save(nuevo);
                    anadidas++;
                }
            }

            String mensaje = anadidas > 0
                    ? "Se repusieron " + anadidas + " unidad(es) de " + nombreNormalizado + "."
                    : "Todas las columnas de " + nombreNormalizado + " ya están al máximo de capacidad.";
            return new ReponerMedicamentoResponse(nombreNormalizado, anadidas, mensaje);
        });
    }

    public DispensarResponse dispensar(String sessionId, DispensarRequest request) {
        String nombre = request.nombre().trim().toUpperCase(Locale.ROOT);
        String fabricante = (request.fabricante() == null || request.fabricante().isBlank())
                ? null
                : request.fabricante().trim().toUpperCase(Locale.ROOT);
        int solicitados = request.cantidad();

        return ejecutarEnSesion(sessionId, () -> {
            obtenerOCrearSesionInterna(sessionId);
            List<ColumnaDispensador> columnas = columnaRepository
                    .findByDispensadorSessionSessionIdAndNombreMedicamentoIgnoreCaseOrderByDispensadorNumeroAscIndiceColumnaAsc(
                            sessionId, nombre
                    );

            List<Medicamento> extraidos = new ArrayList<>();
            LocalDateTime ahora = LocalDateTime.now();

            for (ColumnaDispensador columna : columnas) {
                if (extraidos.size() >= solicitados) {
                    break;
                }

                List<Medicamento> enColumna = new ArrayList<>(
                        medicamentoRepository.findByColumnaIdAndEstadoOrderByFilaAsc(
                                columna.getId(), EstadoMedicamento.EN_STOCK
                        )
                );

                boolean modificada = false;
                Iterator<Medicamento> it = enColumna.iterator();
                while (it.hasNext() && extraidos.size() < solicitados) {
                    Medicamento candidato = it.next();
                    boolean coincide = (fabricante == null)
                            || candidato.getNombreFarmaceutica().equalsIgnoreCase(fabricante);
                    if (coincide) {
                        candidato.setEstado(EstadoMedicamento.DISPENSADO);
                        candidato.setFila(null);
                        candidato.setDispensadoEn(ahora);
                        extraidos.add(candidato);
                        it.remove();
                        modificada = true;
                    }
                }

                if (modificada) {
                    // Compactación FIFO con gravedad: las cajas superiores bajan para ocupar 0..k-1
                    for (int fila = 0; fila < enColumna.size(); fila++) {
                        enColumna.get(fila).setFila(fila);
                    }
                    medicamentoRepository.saveAll(enColumna);
                }
            }

            if (!extraidos.isEmpty()) {
                medicamentoRepository.saveAll(extraidos);
            }

            List<MedicamentoResponse> listaDto = extraidos.stream()
                    .map(MedicamentoResponse::fromEntity)
                    .toList();

            int dispensados = listaDto.size();
            int faltantes = solicitados - dispensados;
            String mensaje = construirMensajeDispensacion(nombre, fabricante, solicitados, dispensados);

            return new DispensarResponse(
                    nombre,
                    fabricante,
                    solicitados,
                    dispensados,
                    faltantes,
                    mensaje,
                    listaDto
            );
        });
    }

    public List<MedicamentoResponse> obtenerMedicamentosDispensados(String sessionId) {
        return ejecutarEnSesion(sessionId, () -> {
            obtenerOCrearSesionInterna(sessionId);
            return medicamentoRepository
                    .findBySessionSessionIdAndEstadoOrderByDispensadoEnDescIdDesc(
                            sessionId, EstadoMedicamento.DISPENSADO
                    )
                    .stream()
                    .map(MedicamentoResponse::fromEntity)
                    .toList();
        });
    }

    public List<DispensadorResponse> reiniciarSesion(String sessionId) {
        return ejecutarEnSesion(sessionId, () -> {
            sessionRepository.findBySessionId(sessionId).ifPresent(existing -> {
                sessionRepository.delete(existing);
                sessionRepository.flush();
            });

            crearYRepoblarSesionInterna(sessionId);
            sessionRepository.flush();

            List<Dispensador> dispensadores = dispensadorRepository.findBySessionSessionIdOrderByNumeroAsc(sessionId);
            List<Medicamento> enStock = medicamentoRepository.findBySessionSessionIdAndEstado(
                    sessionId, EstadoMedicamento.EN_STOCK
            );
            Map<Long, List<Medicamento>> porColumna = agruparPorColumnaOrdenados(enStock);
            return dispensadores.stream()
                    .map(d -> mapDispensador(d, porColumna))
                    .toList();
        });
    }

    public void eliminarSesion(String sessionId) {
        Object lock = sessionLocks.computeIfAbsent(sessionId, k -> new Object());
        synchronized (lock) {
            try {
                transactionTemplate.executeWithoutResult(status ->
                        sessionRepository.findBySessionId(sessionId).ifPresent(sessionRepository::delete)
                );
            } finally {
                sessionLocks.remove(sessionId, lock);
            }
        }
    }

    private <T> T ejecutarEnSesion(String sessionId, Supplier<T> accion) {
        Object lock = sessionLocks.computeIfAbsent(sessionId, k -> new Object());
        synchronized (lock) {
            return transactionTemplate.execute(status -> accion.get());
        }
    }

    private MediBotSession obtenerOCrearSesionInterna(String sessionId) {
        return sessionRepository.findBySessionId(sessionId)
                .map(session -> {
                    session.setLastAccessedAt(LocalDateTime.now());
                    return session;
                })
                .orElseGet(() -> crearYRepoblarSesionInterna(sessionId));
    }

    private MediBotSession crearYRepoblarSesionInterna(String sessionId) {
        LocalDateTime now = LocalDateTime.now();
        MediBotSession session = MediBotSession.builder()
                .sessionId(sessionId)
                .createdAt(now)
                .lastAccessedAt(now)
                .build();

        for (int num = 1; num <= properties.getNumDispensadores(); num++) {
            Dispensador dispensador = Dispensador.builder()
                    .session(session)
                    .numero(num)
                    .numFilas(properties.getNumFilas())
                    .numColumnas(properties.getNumColumnas())
                    .build();

            for (int colIdx = 0; colIdx < properties.getNumColumnas(); colIdx++) {
                ColumnaDispensador columna = ColumnaDispensador.builder()
                        .dispensador(dispensador)
                        .indiceColumna(colIdx)
                        .nombreMedicamento(null)
                        .build();
                dispensador.getColumnas().add(columna);
            }
            session.getDispensadores().add(dispensador);
        }

        MediBotSession saved = sessionRepository.saveAndFlush(session);
        reponerSesionInterna(saved);
        return saved;
    }

    private void reponerSesionInterna(MediBotSession session) {
        for (Dispensador dispensador : session.getDispensadores()) {
            List<ColumnaDispensador> columnas = dispensador.getColumnas();
            boolean sinNombresAsignados = columnas.stream().allMatch(c -> c.getNombreMedicamento() == null);

            if (sinNombresAsignados) {
                int inicio = catalogo.indiceInicioAleatorio();
                for (int j = 0; j < columnas.size(); j++) {
                    ColumnaDispensador col = columnas.get(j);
                    String nombreMed = catalogo.nombrePorIndice(inicio + j);
                    col.setNombreMedicamento(nombreMed);
                    for (int fila = 0; fila < dispensador.getNumFilas(); fila++) {
                        col.getMedicamentos().add(
                                catalogo.crearUnidadAleatoria(nombreMed, session, col, fila)
                        );
                    }
                }
            } else {
                for (ColumnaDispensador col : columnas) {
                    if (col.getNombreMedicamento() == null) {
                        continue;
                    }
                    List<Medicamento> enStock = medicamentoRepository.findByColumnaIdAndEstadoOrderByFilaAsc(
                            col.getId(), EstadoMedicamento.EN_STOCK
                    );
                    for (int fila = enStock.size(); fila < dispensador.getNumFilas(); fila++) {
                        Medicamento nuevo = catalogo.crearUnidadAleatoria(
                                col.getNombreMedicamento(), session, col, fila
                        );
                        medicamentoRepository.save(nuevo);
                    }
                }
            }
        }
    }

    private Map<Long, List<Medicamento>> agruparPorColumnaOrdenados(List<Medicamento> enStock) {
        Map<Long, List<Medicamento>> mapa = new HashMap<>();
        for (Medicamento m : enStock) {
            mapa.computeIfAbsent(m.getColumna().getId(), k -> new ArrayList<>()).add(m);
        }
        mapa.values().forEach(lista -> lista.sort(Comparator.comparingInt(m -> m.getFila() != null ? m.getFila() : 0)));
        return mapa;
    }

    private DispensadorResponse mapDispensador(Dispensador dispensador, Map<Long, List<Medicamento>> porColumna) {
        int numFilas = dispensador.getNumFilas();
        int stockDispensador = 0;
        List<ColumnaResponse> columnasDto = new ArrayList<>();

        for (ColumnaDispensador col : dispensador.getColumnas()) {
            List<Medicamento> unidades = porColumna.getOrDefault(col.getId(), List.of());
            stockDispensador += unidades.size();

            List<MedicamentoResponse> celdas = new ArrayList<>(Collections.nCopies(numFilas, null));
            for (Medicamento u : unidades) {
                if (u.getFila() != null && u.getFila() >= 0 && u.getFila() < numFilas) {
                    celdas.set(u.getFila(), MedicamentoResponse.fromEntity(u));
                }
            }

            columnasDto.add(new ColumnaResponse(
                    col.getIndiceColumna(),
                    col.getNombreMedicamento(),
                    unidades.size(),
                    numFilas,
                    celdas
            ));
        }

        return new DispensadorResponse(
                dispensador.getNumero(),
                numFilas,
                dispensador.getNumColumnas(),
                stockDispensador,
                numFilas * dispensador.getNumColumnas(),
                columnasDto
        );
    }

    private String construirMensajeDispensacion(String nombre, String fabricante, int solicitados, int dispensados) {
        String filtro = fabricante != null ? " (fabricante " + fabricante + ")" : "";
        if (dispensados == 0) {
            return "No se encontró stock disponible de " + nombre + filtro + " en ningún dispensador.";
        }
        if (dispensados < solicitados) {
            return "Dispensación parcial: se entregaron " + dispensados + " de " + solicitados
                    + " unidad(es) de " + nombre + filtro + ".";
        }
        return "Se dispensaron " + dispensados + " unidad(es) de " + nombre + filtro + " correctamente.";
    }
}
