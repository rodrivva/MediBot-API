package com.rodrigodiazq.medibotapi.dto;

import java.util.List;
import java.util.Map;

public record EstadoSesionResponse(
        String sessionIdResumen,
        int numDispensadores,
        int stockActual,
        int capacidadTotal,
        long totalDispensados,
        List<String> medicamentosEnDispensadores,
        Map<String, List<String>> fabricantesPorMedicamento
) {
}
