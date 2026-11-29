package com.example.Proyecto_Eventos_Venta_Boletos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Un boleto de la compra tal como se muestra en la confirmación: cada boleto tiene su propio código y QR,
 * para que cada persona entre con el suyo.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class BoletoDigitalDTO {

    private int numero;      // 1, 2, 3...
    private int total;       // cuántos boletos tiene la compra
    private String codigo;   // lo que contiene el QR: código de pedido + asiento (KT-2026-ABC234-D8) o + G1, G2... en general
    private String asiento;  // "D8" o "General"
    private String zona;
    private Double precio;
    private String qrSvg;    // QR generado con QrSvg
}
