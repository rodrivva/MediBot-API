package com.rodrigodiazq.medibotapi.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "dispensadores",
        uniqueConstraints = @UniqueConstraint(columnNames = {"medibot_session_id", "numero"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Dispensador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medibot_session_id", nullable = false)
    private MediBotSession session;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "num_filas", nullable = false)
    private int numFilas;

    @Column(name = "num_columnas", nullable = false)
    private int numColumnas;

    @OneToMany(mappedBy = "dispensador", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("indiceColumna ASC")
    @Builder.Default
    private List<ColumnaDispensador> columnas = new ArrayList<>();
}
