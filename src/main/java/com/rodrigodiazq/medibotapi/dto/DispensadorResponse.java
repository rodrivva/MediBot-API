package com.rodrigodiazq.medibotapi.dto;

import java.util.List;

public record DispensadorResponse(
        int numero,
        int numFilas,
        int numColumnas,
        int stockActual,
        int capacidadTotal,
        List<ColumnaResponse> columnas
) {
}
