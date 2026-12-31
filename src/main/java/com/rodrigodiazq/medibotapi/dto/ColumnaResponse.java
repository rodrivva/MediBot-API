package com.rodrigodiazq.medibotapi.dto;

import java.util.List;

public record ColumnaResponse(
        int indiceColumna,
        String nombreMedicamento,
        int ocupadas,
        int capacidad,
        List<MedicamentoResponse> celdas
) {
}
