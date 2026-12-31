package com.rodrigodiazq.medibotapi.service;

import com.rodrigodiazq.medibotapi.dto.*;
import com.rodrigodiazq.medibotapi.exception.DispensadorNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class FarmaciaServiceTest {

    @Autowired
    private FarmaciaService farmaciaService;

    @Test
    void inicializaCuatroDispensadoresSeisPorSeisEnNuevaSesion() {
        String sessionId = "test-" + UUID.randomUUID();
        try {
            List<DispensadorResponse> dispensadores = farmaciaService.obtenerDispensadores(sessionId);

            assertThat(dispensadores).hasSize(4);
            for (int i = 0; i < 4; i++) {
                DispensadorResponse d = dispensadores.get(i);
                assertThat(d.numero()).isEqualTo(i + 1);
                assertThat(d.numFilas()).isEqualTo(6);
                assertThat(d.numColumnas()).isEqualTo(6);
                assertThat(d.stockActual()).isEqualTo(36);
                assertThat(d.columnas()).hasSize(6);
                // Dentro de un dispensador los 6 medicamentos son distintos
                long distintos = d.columnas().stream()
                        .map(ColumnaResponse::nombreMedicamento)
                        .distinct()
                        .count();
                assertThat(distintos).isEqualTo(6);
            }

            EstadoSesionResponse estado = farmaciaService.obtenerEstadoSesion(sessionId);
            assertThat(estado.stockActual()).isEqualTo(144);
            assertThat(estado.capacidadTotal()).isEqualTo(144);
            assertThat(estado.totalDispensados()).isZero();
        } finally {
            farmaciaService.eliminarSesion(sessionId);
        }
    }

    @Test
    void dispensaEnOrdenFifoYCompactaLaColumna() {
        String sessionId = "test-" + UUID.randomUUID();
        try {
            DispensadorResponse disp1 = farmaciaService.obtenerDispensador(sessionId, 1);
            ColumnaResponse col0 = disp1.columnas().getFirst();
            String nombreMed = col0.nombreMedicamento();
            Long idFila0 = col0.celdas().get(0).id();
            Long idFila1 = col0.celdas().get(1).id();
            Long idFila2 = col0.celdas().get(2).id();

            DispensarResponse res = farmaciaService.dispensar(
                    sessionId,
                    new DispensarRequest(nombreMed.toLowerCase(), 2, null)
            );

            assertThat(res.dispensados()).isEqualTo(2);
            assertThat(res.faltantes()).isZero();
            assertThat(res.medicamentos()).extracting(MedicamentoResponse::id)
                    .containsExactly(idFila0, idFila1);

            // Verificar compactación: la antigua fila 2 ahora está en fila 0 y filas 4..5 están vacías
            DispensadorResponse disp1Actualizado = farmaciaService.obtenerDispensador(sessionId, 1);
            ColumnaResponse col0Actualizada = disp1Actualizado.columnas().getFirst();
            assertThat(col0Actualizada.ocupadas()).isEqualTo(4);
            assertThat(col0Actualizada.celdas().get(0).id()).isEqualTo(idFila2);
            assertThat(col0Actualizada.celdas().get(4)).isNull();
            assertThat(col0Actualizada.celdas().get(5)).isNull();

            // Verificar historial de dispensados
            List<MedicamentoResponse> historial = farmaciaService.obtenerMedicamentosDispensados(sessionId);
            assertThat(historial).hasSize(2);
        } finally {
            farmaciaService.eliminarSesion(sessionId);
        }
    }

    @Test
    void dispensaConFiltroDeFabricanteYReponeRespetandoColumnas() {
        String sessionId = "test-" + UUID.randomUUID();
        try {
            DispensadorResponse disp1 = farmaciaService.obtenerDispensador(sessionId, 1);
            ColumnaResponse col = disp1.columnas().get(2);
            String nombreMed = col.nombreMedicamento();
            MedicamentoResponse objetivo = col.celdas().get(3); // una unidad intermedia
            String fabricante = objetivo.nombreFarmaceutica();

            DispensarResponse res = farmaciaService.dispensar(
                    sessionId,
                    new DispensarRequest(nombreMed, 1, fabricante)
            );

            assertThat(res.dispensados()).isEqualTo(1);
            assertThat(res.medicamentos().getFirst().nombreFarmaceutica()).isEqualTo(fabricante);

            // Reponer 1 unidad de ese medicamento
            ReponerMedicamentoResponse repUno = farmaciaService.reponerMedicamento(sessionId, nombreMed);
            assertThat(repUno.unidadesAnadidas()).isGreaterThanOrEqualTo(1);

            // Vaciar por completo todas las existencias de nombreMed y reponer todo
            farmaciaService.dispensar(sessionId, new DispensarRequest(nombreMed, 24, null));
            List<DispensadorResponse> trasReponer = farmaciaService.reponerTodo(sessionId);

            // Debe mantener el mismo nombre de medicamento en la columna 2 del dispensador 1 y volver a 36/36
            assertThat(trasReponer.getFirst().columnas().get(2).nombreMedicamento()).isEqualTo(nombreMed);
            assertThat(trasReponer.getFirst().stockActual()).isEqualTo(36);
        } finally {
            farmaciaService.eliminarSesion(sessionId);
        }
    }

    @Test
    void aislaCompletamenteDosSesionesDistintasYPermiteReset() {
        String sesionA = "session-a-" + UUID.randomUUID();
        String sesionB = "session-b-" + UUID.randomUUID();
        try {
            List<DispensadorResponse> dispsA = farmaciaService.obtenerDispensadores(sesionA);
            farmaciaService.obtenerDispensadores(sesionB);

            String medA = dispsA.getFirst().columnas().getFirst().nombreMedicamento();
            farmaciaService.dispensar(sesionA, new DispensarRequest(medA, 3, null));

            assertThat(farmaciaService.obtenerEstadoSesion(sesionA).stockActual()).isEqualTo(141);
            assertThat(farmaciaService.obtenerEstadoSesion(sesionA).totalDispensados()).isEqualTo(3);

            // Sesión B permanece intacta
            assertThat(farmaciaService.obtenerEstadoSesion(sesionB).stockActual()).isEqualTo(144);
            assertThat(farmaciaService.obtenerEstadoSesion(sesionB).totalDispensados()).isZero();

            // Reset de sesión A limpia su historial y repone a 144 sin afectar a sesión B
            farmaciaService.reiniciarSesion(sesionA);
            assertThat(farmaciaService.obtenerEstadoSesion(sesionA).stockActual()).isEqualTo(144);
            assertThat(farmaciaService.obtenerEstadoSesion(sesionA).totalDispensados()).isZero();
            assertThat(farmaciaService.obtenerEstadoSesion(sesionB).stockActual()).isEqualTo(144);
        } finally {
            farmaciaService.eliminarSesion(sesionA);
            farmaciaService.eliminarSesion(sesionB);
        }
    }

    @Test
    void lanzaExcepcionSiDispensadorNoExiste() {
        String sessionId = "test-" + UUID.randomUUID();
        try {
            assertThatThrownBy(() -> farmaciaService.obtenerDispensador(sessionId, 9))
                    .isInstanceOf(DispensadorNotFoundException.class);
        } finally {
            farmaciaService.eliminarSesion(sessionId);
        }
    }
}
