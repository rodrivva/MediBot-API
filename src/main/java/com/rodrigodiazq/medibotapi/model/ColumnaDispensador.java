package com.rodrigodiazq.medibotapi.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "columnas_dispensador",
        uniqueConstraints = @UniqueConstraint(columnNames = {"dispensador_id", "indice_columna"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ColumnaDispensador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dispensador_id", nullable = false)
    private Dispensador dispensador;

    @Column(name = "indice_columna", nullable = false)
    private int indiceColumna;

    @Column(name = "nombre_medicamento", length = 32)
    private String nombreMedicamento;

    @OneToMany(mappedBy = "columna", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Medicamento> medicamentos = new ArrayList<>();
}
