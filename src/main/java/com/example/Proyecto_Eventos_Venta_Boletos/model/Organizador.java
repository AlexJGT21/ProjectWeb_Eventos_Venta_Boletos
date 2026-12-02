package com.example.Proyecto_Eventos_Venta_Boletos.model;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "organizadores")
public class Organizador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 50)
    private String nombre;

    @Column(name = "telefono", nullable = false)
    private String telefono;

    // El correo es el usuario para iniciar sesión: no se puede repetir
    @Column(name = "correo", nullable = false, unique = true)
    private String correo;

    @Column(name = "contrasenia")
    private String contrasenia;

    // Formato del <input type="date"> del perfil (yyyy-MM-dd)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @Column(name = "fechaNacimiento")
    private LocalDate fechaNacimiento;

    //LADO INVERSO
    @OneToMany(mappedBy = "organizador", cascade = CascadeType.ALL)
    private List<Evento> eventos;

    @Override
    public String toString() {
        return "Organizador{" +
                "id=" + id +
                ", nombre='" + nombre + '\'' +
                ", telefono='" + telefono + '\'' +
                ", correo='" + correo + '\'' +
                ", fechaNacimiento=" + fechaNacimiento +
                '}';
    }

}
