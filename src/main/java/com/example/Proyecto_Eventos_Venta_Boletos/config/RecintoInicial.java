package com.example.Proyecto_Eventos_Venta_Boletos.config;

import com.example.Proyecto_Eventos_Venta_Boletos.service.RecintoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Guarda en la base de datos la plantilla del recinto (Recinto, Zona, Asiento y TipoBoleto) a partir de
 * MapaRecinto. Se ejecuta primero (@Order(0)) para que los eventos de prueba y las ventas ya encuentren
 * los asientos. Reiniciar la aplicación no duplica nada.
 */
@Component
@Order(0)
public class RecintoInicial implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(RecintoInicial.class);

    private final RecintoService recintoService;

    public RecintoInicial(RecintoService recintoService) {
        this.recintoService = recintoService;
    }

    @Override
    public void run(String... args) {
        recintoService.asegurarPlantilla();
        log.info("Plantilla de recinto lista en la base de datos");
    }
}
