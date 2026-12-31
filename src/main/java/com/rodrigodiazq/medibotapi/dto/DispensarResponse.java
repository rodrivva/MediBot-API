package com.rodrigodiazq.medibotapi.dto;

import java.util.List;

public record DispensarResponse(
        String nombre,
        String fabricante,
        int solicitados,
        int dispensados,
        int faltantes,
        String mensaje,
        List<MedicamentoResponse> medicamentos
) {
}
