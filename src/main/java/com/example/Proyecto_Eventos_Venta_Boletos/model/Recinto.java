package com.example.Proyecto_Eventos_Venta_Boletos.model;

import java.util.List;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "Recinto")
public class Recinto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 70)
    private String nombre;

    @Column(name = "direccion", nullable = false, length = 150)
    private String direccion;

    @Lob
    // Opcional: la plantilla de Konticket se dibuja en la página, no necesita imagen
    @Column(name = "croquis", columnDefinition = "LONGBLOB")
    private byte[] croquis;

    //LADO INVERSO
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "recinto", cascade = CascadeType.ALL)
    private List<Zona> zonas;

    //@OneToMany(mappedBy = "recinto",  cascade = CascadeType.ALL)
    //private List<Evento> eventos;

    @Override
    public String toString() {
        return "Recinto{" +
                "id=" + id +
                ", nombre='" + nombre + '\'' +
                ", direccion='" + direccion + '\'' +
                '}';
    }

}
