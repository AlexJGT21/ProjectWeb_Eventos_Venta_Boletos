package com.example.Proyecto_Eventos_Venta_Boletos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Una compra del asistente tal como se muestra en "Mis Boletos" (tarjeta y pase digital).
 * Se arma con los datos guardados de la compra y sus boletos, nunca con datos de ejemplo.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CompraResumenDTO {

    private Long compraId;
    private String codigoPedido;
    private String codigoAcceso;     // código del primer boleto (el mismo QR que muestra la confirmación)
    private Long eventoId;
    private String eventoNombre;
    private String eventoCategoria;
    private String eventoDescripcion;
    private String lugar;
    private LocalDateTime fechaEvento;
    private String fechaCompleta;    // "SÁBADO 26 DE SEPTIEMBRE, 2026"
    private String fechaCorta;       // "26 SEP 2026"
    private String hora;             // "20:30"
    private String zona;
    private String asientos;         // "D8, E8" o "Admisión general"
    private int cantidad;
    private Double total;
    private String titular;
    private long diasRestantes;      // días de calendario que faltan (negativo si ya pasó)
    private String qrSvg;            // QR del código de acceso (solo se genera para el pase destacado)

    public boolean isPasado() {
        return fechaEvento != null && fechaEvento.isBefore(LocalDateTime.now());
    }

    // "HOY", "MAÑANA", "EN 3 DÍAS"
    public String getTextoDias() {
        if (diasRestantes == 0) return "HOY";
        if (diasRestantes == 1) return "MAÑANA";
        return "EN " + diasRestantes + " DÍAS";
    }
}
