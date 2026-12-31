package com.rodrigodiazq.medibotapi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record DispensarRequest(
        @NotBlank(message = "Debes indicar el nombre del medicamento (ej. M05)")
        String nombre,

        @Min(value = 1, message = "La cantidad a dispensar debe ser al menos 1")
        @Max(value = 144, message = "La cantidad solicitada supera la capacidad máxima del MediBot")
        int cantidad,

        String fabricante
) {
}
