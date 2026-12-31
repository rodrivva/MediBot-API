package com.rodrigodiazq.medibotapi.config;

import com.rodrigodiazq.medibotapi.model.ColumnaDispensador;
import com.rodrigodiazq.medibotapi.model.EstadoMedicamento;
import com.rodrigodiazq.medibotapi.model.MediBotSession;
import com.rodrigodiazq.medibotapi.model.Medicamento;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class MediBotCatalogo {

    public static final List<String> NOM_MEDICAMENTOS = List.of(
            "M01", "M02", "M03", "M04", "M05",
            "M06", "M07", "M08", "M09", "M10",
            "M11", "M12", "M13", "M14", "M15",
            "M16", "M17", "M18", "M19", "M20",
            "M21", "M22", "M23", "M24", "M25",
            "M26", "M27", "M28", "M29", "M30",
            "M31", "M32", "M33", "M34", "M35",
            "M36", "M37", "M38", "M39", "M40"
    );

    public static final List<String> NOMBRES_FARMACEUTICAS = List.of(
            "F01", "F02", "F03", "F04", "F05",
            "F06", "F07", "F08", "F09", "F10",
            "F11", "F12", "F13", "F14", "F15",
            "F16", "F17", "F18", "F19", "F20",
            "F21", "F22", "F23", "F24", "F25",
            "F26", "F27", "F28", "F29", "F30",
            "F31", "F32", "F33", "F34", "F35",
            "F36", "F37", "F38", "F39", "F40"
    );

    public int totalMedicamentos() {
        return NOM_MEDICAMENTOS.size();
    }

    public int indiceInicioAleatorio() {
        return ThreadLocalRandom.current().nextInt(NOM_MEDICAMENTOS.size());
    }

    public String nombrePorIndice(int indice) {
        int normalizado = Math.floorMod(indice, NOM_MEDICAMENTOS.size());
        return NOM_MEDICAMENTOS.get(normalizado);
    }

    public Medicamento crearUnidadAleatoria(
            String nombre,
            MediBotSession session,
            ColumnaDispensador columna,
            int fila
    ) {
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        int codigoUnidad = rand.nextInt(100) + 1;
        String indicaciones = "Tomar cada " + ((rand.nextInt(12) + 1) * 2) + " horas";
        String farmaceutica = NOMBRES_FARMACEUTICAS.get(rand.nextInt(NOMBRES_FARMACEUTICAS.size()));
        boolean necesitaReceta = rand.nextBoolean();

        return Medicamento.builder()
                .session(session)
                .columna(columna)
                .codigoUnidad(codigoUnidad)
                .nombre(nombre)
                .nombreFarmaceutica(farmaceutica)
                .indicaciones(indicaciones)
                .necesitaReceta(necesitaReceta)
                .estado(EstadoMedicamento.EN_STOCK)
                .fila(fila)
                .build();
    }
}
