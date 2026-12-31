package com.rodrigodiazq.medibotapi.dto;

import com.rodrigodiazq.medibotapi.model.Medicamento;

import java.time.LocalDateTime;

public record MedicamentoResponse(
        Long id,
        int codigoUnidad,
        String nombre,
        String nombreFarmaceutica,
        String indicaciones,
        boolean necesitaReceta,
        int dispensadorNumero,
        int columnaIndice,
        Integer fila,
        LocalDateTime dispensadoEn,
        String etiqueta
) {
    public static MedicamentoResponse fromEntity(Medicamento m) {
        return new MedicamentoResponse(
                m.getId(),
                m.getCodigoUnidad(),
                m.getNombre(),
                m.getNombreFarmaceutica(),
                m.getIndicaciones(),
                m.isNecesitaReceta(),
                m.getColumna().getDispensador().getNumero(),
                m.getColumna().getIndiceColumna(),
                m.getFila(),
                m.getDispensadoEn(),
                m.toString()
        );
    }
}
