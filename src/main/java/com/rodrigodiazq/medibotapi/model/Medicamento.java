package com.rodrigodiazq.medibotapi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "medicamentos",
        indexes = {
                @Index(name = "idx_med_session_estado", columnList = "medibot_session_id, estado"),
                @Index(name = "idx_med_columna_estado_fila", columnList = "columna_id, estado, fila")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Medicamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medibot_session_id", nullable = false)
    private MediBotSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "columna_id", nullable = false)
    private ColumnaDispensador columna;

    @Column(name = "codigo_unidad", nullable = false)
    private Integer codigoUnidad;

    @NotBlank(message = "El nombre del medicamento no puede estar en blanco")
    @Column(name = "nombre", nullable = false, length = 32)
    private String nombre;

    @NotBlank(message = "El nombre de la farmacéutica no puede estar en blanco")
    @Column(name = "nombre_farmaceutica", nullable = false, length = 32)
    private String nombreFarmaceutica;

    @NotBlank(message = "Las indicaciones del medicamento no pueden estar en blanco")
    @Column(name = "indicaciones", nullable = false)
    private String indicaciones;

    @Column(name = "necesita_receta", nullable = false)
    private boolean necesitaReceta;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 16)
    private EstadoMedicamento estado;

    @Column(name = "fila")
    private Integer fila;

    @Column(name = "dispensado_en")
    private LocalDateTime dispensadoEn;

    @Override
    public String toString() {
        return "[" + this.nombre + "-" + this.codigoUnidad + "-" + this.nombreFarmaceutica + "]";
    }
}
