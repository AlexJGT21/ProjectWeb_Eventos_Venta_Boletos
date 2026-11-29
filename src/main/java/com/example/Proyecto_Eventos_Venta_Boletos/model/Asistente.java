package com.example.Proyecto_Eventos_Venta_Boletos.model;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDate;
import java.util.List;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(name = "asistentes")
public class Asistente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 50)
    private String nombre;

    @Column(name = "telefono", nullable = false)
    private String telefono;

    // Un asistente por correo (las compras sin cuenta reutilizan el mismo registro)
    @Column(name = "correo", nullable = false, unique = true)
    private String correo;

    @Column(name = "contrasenia", nullable = false)
    private String contrasenia;

    @Column(name = "fechaNacimiento")
    private LocalDate fechaNacimiento;

    // true cuando la persona creó su cuenta en /registro. Las cuentas que se crean solas
    // al comprar sin registrarse quedan en false/null y no pueden iniciar sesión hasta registrarse.
    @Column(name = "registrado")
    private Boolean registrado;

    public boolean isCuentaActiva() {
        return Boolean.TRUE.equals(registrado);
    }

    //LADO INVERSO
    @OneToMany(mappedBy = "asistente", cascade = CascadeType.ALL)
    private List<Compra> compras;

    @Override
    public String toString() {
        return "Asistente{" +
                "id=" + id +
                ", nombre='" + nombre + '\'' +
                ", telefono='" + telefono + '\'' +
                ", correo='" + correo + '\'' +
                ", contrasenia='" + contrasenia + '\'' +
                ", fechaNacimiento=" + fechaNacimiento +
                ", registrado=" + registrado +
                '}';
    }

}
