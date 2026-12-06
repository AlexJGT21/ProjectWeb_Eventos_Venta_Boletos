package com.example.Proyecto_Eventos_Venta_Boletos.service;

import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.TipoAsientoENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.TipoBoletoENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.TipoZonaENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Asiento;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Recinto;
import com.example.Proyecto_Eventos_Venta_Boletos.model.TipoBoleto;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Zona;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AsientoRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.RecintoRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.TipoBoletoRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.ZonaRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.util.MapaRecinto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Guarda en la base de datos la plantilla de recinto de MapaRecinto (el mapa que se dibuja en la venta
 * de boletos): un Recinto, sus Zonas, los Asientos de las zonas numeradas y el catálogo de TipoBoleto.
 * MapaRecinto sigue siendo la fuente de la distribución; aquí solo se persiste y se consulta.
 */
@Service
public class RecintoService {

    private static final String DIRECCION_PLANTILLA = "Cd. Obregón, Sonora";

    private final RecintoRepository recintoRepository;
    private final ZonaRepository zonaRepository;
    private final AsientoRepository asientoRepository;
    private final TipoBoletoRepository tipoBoletoRepository;

    public RecintoService(RecintoRepository recintoRepository, ZonaRepository zonaRepository,
                          AsientoRepository asientoRepository, TipoBoletoRepository tipoBoletoRepository) {
        this.recintoRepository = recintoRepository;
        this.zonaRepository = zonaRepository;
        this.asientoRepository = asientoRepository;
        this.tipoBoletoRepository = tipoBoletoRepository;
    }

    /**
     * Crea lo que falte de la plantilla (recinto, zonas, asientos y tipos de boleto). Se puede llamar
     * las veces que sea: lo que ya existe no se duplica.
     */
    @Transactional
    public Recinto asegurarPlantilla() {
        Recinto recinto = recintoRepository.findFirstByNombre(MapaRecinto.NOMBRE_PLANTILLA)
                .orElseGet(() -> recintoRepository.save(Recinto.builder()
                        .nombre(MapaRecinto.NOMBRE_PLANTILLA)
                        .direccion(DIRECCION_PLANTILLA)
                        .build()));

        for (MapaRecinto.Zona datos : MapaRecinto.ZONAS) {
            TipoZonaENUM tipoZona = TipoZonaENUM.valueOf(datos.codigo());
            Zona zona = zonaRepository.findByRecintoIdAndTipo(recinto.getId(), tipoZona)
                    .orElseGet(() -> zonaRepository.save(Zona.builder()
                            .recinto(recinto)
                            .nombreZona(datos.nombre())
                            .tipo(tipoZona)
                            .build()));

            if (datos.isNumerada() && asientoRepository.countByZonaId(zona.getId()) == 0) {
                TipoAsientoENUM tipoAsiento = TipoAsientoENUM.valueOf(datos.codigo());
                List<Asiento> asientos = new ArrayList<>();
                for (int fila = 1; fila <= datos.filas().size(); fila++) {
                    for (int numero = 1; numero <= datos.asientosPorFila(); numero++) {
                        asientos.add(Asiento.builder()
                                .zona(zona)
                                .fila(fila)
                                .numero(numero)
                                .tipo(tipoAsiento)
                                .build());
                    }
                }
                asientoRepository.saveAll(asientos);
            }

            TipoBoletoENUM tipoBoleto = TipoBoletoENUM.valueOf(datos.codigo());
            if (tipoBoletoRepository.findByTipoBoleto(tipoBoleto).isEmpty()) {
                tipoBoletoRepository.save(TipoBoleto.builder()
                        .tipoBoleto(tipoBoleto)
                        .cantidadDisponible(datos.getTotalAsientos()) // 0 en zonas de pie: el aforo lo define cada evento
                        .caracteristicas(datos.descripcion())
                        .build());
            }
        }
        return recinto;
    }

    /** Recinto de la plantilla (lo crea si todavía no existe). */
    @Transactional
    public Recinto plantilla() {
        return recintoRepository.findFirstByNombre(MapaRecinto.NOMBRE_PLANTILLA)
                .orElseGet(this::asegurarPlantilla);
    }

    /** Asiento guardado que corresponde al código de la venta (ej. "D8" de LATERAL_AZUL) en ese recinto. */
    @Transactional(readOnly = true)
    public Optional<Asiento> buscarAsiento(Recinto recinto, String zonaCodigo, String codigoAsiento) {
        if (recinto == null || zonaCodigo == null) return Optional.empty();
        Optional<MapaRecinto.Zona> datos = MapaRecinto.porCodigo(zonaCodigo);
        if (datos.isEmpty() || !datos.get().existeAsiento(codigoAsiento)) return Optional.empty();
        int fila = datos.get().indiceFila(codigoAsiento);
        int numero = Integer.parseInt(codigoAsiento.substring(1));
        return zonaRepository.findByRecintoIdAndTipo(recinto.getId(), TipoZonaENUM.valueOf(zonaCodigo))
                .flatMap(zona -> asientoRepository.findByZonaIdAndFilaAndNumero(zona.getId(), fila, numero));
    }

    /** Tipo del catálogo que corresponde al nombre de un tipo de boleto ("Lateral Azul" → LATERAL_AZUL), si hay zona con ese nombre. */
    @Transactional(readOnly = true)
    public Optional<TipoBoleto> categoriaDe(String tipoNombre) {
        return MapaRecinto.porNombreDeBoleto(tipoNombre)
                .flatMap(zona -> tipoBoletoRepository.findByTipoBoleto(TipoBoletoENUM.valueOf(zona.codigo())));
    }
}
