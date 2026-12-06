package com.example.Proyecto_Eventos_Venta_Boletos.config;

import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.EstadoEventoENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Evento;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Organizador;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.EventoRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.OrganizadorRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.service.OrganizadorService;
import com.example.Proyecto_Eventos_Venta_Boletos.util.MapaRecinto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Crea eventos de prueba para el organizador por defecto (organizador@konticket.mx),
 * para no tener que capturarlos a mano cada vez que se prueba la aplicación.
 *
 * - Se ejecuta después de OrganizadorInicial (@Order), que es el que crea al organizador.
 * - Cada evento se crea solo si ese organizador todavía no tiene uno con el mismo nombre:
 *   reiniciar la aplicación no los duplica, y si borras uno se vuelve a crear al iniciar.
 * - Las fechas se calculan a partir del día en que se crean (hoy, este fin de semana, en 10 días...).
 * - Se guardan con OrganizadorService.procesarYGuardarEvento, igual que desde el formulario.
 * - Para no crearlos, pon konticket.eventos-prueba=false en application.properties.
 */
@Component
@Order(2)
public class EventosIniciales implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(EventosIniciales.class);
    private static final String CORREO_ORGANIZADOR = "organizador@konticket.mx";

    @Value("${konticket.eventos-prueba:true}")
    private boolean eventosPruebaActivados;

    private final OrganizadorRepository organizadorRepository;
    private final EventoRepository eventoRepository;
    private final OrganizadorService organizadorService;

    public EventosIniciales(OrganizadorRepository organizadorRepository, EventoRepository eventoRepository,
                            OrganizadorService organizadorService) {
        this.organizadorRepository = organizadorRepository;
        this.eventoRepository = eventoRepository;
        this.organizadorService = organizadorService;
    }

    // Un tipo de boleto (o una zona del mapa, en eventos con Mapa Numerado)
    private record TipoPrueba(String nombre, double precio, int aforo, String descripcion) {}

    private record EventoPrueba(String nombre, String descripcion, String categoria, String lugar,
                                LocalDateTime fecha, String modalidad, EstadoEventoENUM estado,
                                Integer capacidad, Color colorBanner, List<TipoPrueba> tipos) {}

    @Override
    public void run(String... args) {
        if (!eventosPruebaActivados) {
            return;
        }
        Organizador organizador = organizadorRepository.findByCorreo(CORREO_ORGANIZADOR).orElse(null);
        if (organizador == null) {
            log.warn("No se crearon eventos de prueba: no existe el organizador {}", CORREO_ORGANIZADOR);
            return;
        }

        Set<String> nombresExistentes = eventoRepository.findByOrganizadorId(organizador.getId()).stream()
                .map(e -> MapaRecinto.normalizar(e.getNombre()))
                .collect(Collectors.toSet());

        int creados = 0;
        for (EventoPrueba prueba : eventosDePrueba()) {
            if (nombresExistentes.contains(MapaRecinto.normalizar(prueba.nombre()))) {
                continue; // ya existe, no se duplica
            }
            try {
                guardar(prueba, organizador.getId());
                creados++;
            } catch (RuntimeException e) {
                log.warn("No se pudo crear el evento de prueba «{}»: {}", prueba.nombre(), e.getMessage());
            }
        }

        actualizarRecintoRock(organizador.getId());

        if (creados > 0) {
            log.info("Se crearon {} eventos de prueba para {}", creados, CORREO_ORGANIZADOR);
        }
    }

    private void guardar(EventoPrueba prueba, Long organizadorId) {
        Evento evento = new Evento();
        evento.setNombre(prueba.nombre());
        evento.setDescripcion(prueba.descripcion());
        evento.setCategoria(prueba.categoria());
        evento.setLugar(prueba.lugar());
        evento.setFechaHoraEvento(prueba.fecha());
        evento.setModalidadAsientos(prueba.modalidad());
        evento.setEstadoEvento(prueba.estado());
        evento.setCapacidad(prueba.capacidad());
        evento.setImagenEvento(generarBanner(prueba.colorBanner()));

        // Mismas listas que manda el formulario (tipoId vacío = boleto nuevo)
        List<Long> ids = new ArrayList<>();
        List<String> nombres = new ArrayList<>();
        List<Double> precios = new ArrayList<>();
        List<Integer> aforos = new ArrayList<>();
        List<String> descripciones = new ArrayList<>();
        for (TipoPrueba tipo : prueba.tipos()) {
            ids.add(null);
            nombres.add(tipo.nombre());
            precios.add(tipo.precio());
            aforos.add(tipo.aforo());
            descripciones.add(tipo.descripcion());
        }

        organizadorService.procesarYGuardarEvento(evento, null, null, organizadorId,
                ids, nombres, precios, aforos, descripciones);
    }

    /**
     * Eventos variados para probar el catálogo: filtros de género (Indie, Rock, Electrónica, Urbano),
     * "Hoy", "Este fin de semana", "Próximo mes", Mapa Numerado, Entrada General, agotado y sin boletos.
     */
    private List<EventoPrueba> eventosDePrueba() {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDate hoy = ahora.toLocalDate();

        // Hoy en la noche (si ya es muy tarde, mañana)
        LocalDateTime hoyEnLaNoche = ahora.getHour() < 22 ? hoy.atTime(23, 0) : hoy.plusDays(1).atTime(21, 0);
        // Este sábado a las 21:00 (si ya pasó, el siguiente)
        LocalDateTime esteSabado = hoy.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)).atTime(21, 0);
        if (esteSabado.isBefore(ahora)) {
            esteSabado = esteSabado.plusWeeks(1);
        }

        return List.of(
                new EventoPrueba("Noche de Indie en el Foro",
                        "Tres bandas independientes de la región en una sola noche.",
                        "Indie", "Foro Konticket, Cd. Obregón", esteSabado,
                        "GENERAL", EstadoEventoENUM.DISPONIBLE, 400, new Color(0x7C3AED),
                        List.of(new TipoPrueba("General", 350, 300, "Acceso a la pista"),
                                new TipoPrueba("VIP", 700, 80, "Zona preferente frente al escenario y barra exclusiva"))),

                new EventoPrueba("Rock en la Explanada",
                        "Lo mejor del rock nacional en el estadio, con escenario lateral.",
                        "Rock", "Estadio Konticket, Cd. Obregón", hoy.plusDays(10).atTime(20, 0),
                        "NUMERADO", EstadoEventoENUM.DISPONIBLE, null, new Color(0xE6005C),
                        List.of(new TipoPrueba("Palco VIP", 1500, 0, "Palcos frente a la cancha"),
                                new TipoPrueba("Zona Fan Sillas", 900, 0, "Sillas frente al escenario"),
                                new TipoPrueba("Zona Fan Pie", 600, 500, "Cancha general de pie"),
                                new TipoPrueba("Preferente", 450, 0, "Gradería preferente"),
                                new TipoPrueba("General", 300, 0, "Gradería oriente"))),

                new EventoPrueba("Electrónica Sunset Fest",
                        "Seis horas de música electrónica al atardecer con DJs invitados.",
                        "Electrónica", "Parque Konticket, Cd. Obregón", hoy.plusDays(20).atTime(18, 0),
                        "GENERAL", EstadoEventoENUM.DISPONIBLE, 900, new Color(0x0EA5E9),
                        List.of(new TipoPrueba("Early Access", 400, 200, "Entrada antes de las 7 pm"),
                                new TipoPrueba("General", 550, 600, "Acceso general"),
                                new TipoPrueba("Backstage", 1200, 50, "Acceso a backstage y zona lounge"))),

                new EventoPrueba("Urbano Fest Obregón",
                        "Noche de reguetón y trap con artistas locales.",
                        "Urbano", "Salón Konticket, Cd. Obregón", hoyEnLaNoche,
                        "GENERAL", EstadoEventoENUM.DISPONIBLE, 400, new Color(0xF97316),
                        List.of(new TipoPrueba("General", 280, 400, "Acceso general"))),

                new EventoPrueba("Acústico Íntimo",
                        "Concierto acústico con cupo limitado. Boletos agotados.",
                        "Indie", "Café Konticket, Cd. Obregón", hoy.plusDays(6).atTime(20, 30),
                        "GENERAL", EstadoEventoENUM.AGOTADO, 60, new Color(0x10B981),
                        List.of(new TipoPrueba("General", 250, 60, "Mesa compartida"))),

                new EventoPrueba("Las Voces del Desierto",
                        "Obra de teatro sobre historias de la región.",
                        "Arte y Teatro", "Teatro Konticket, Cd. Obregón", hoy.plusDays(35).atTime(19, 0),
                        "GENERAL", EstadoEventoENUM.DISPONIBLE, 150, new Color(0xA16207),
                        List.of(new TipoPrueba("Butaca", 250, 150, "Butaca numerada en sala"))),

                // Sin tipos de boleto: aparece como "Próximamente"
                new EventoPrueba("Festival Distorsión",
                        "Festival de música en vivo. Boletos a la venta muy pronto.",
                        "Música en Vivo / Festivales", "Explanada Konticket, Cd. Obregón", hoy.plusDays(45).atTime(16, 0),
                        "GENERAL", EstadoEventoENUM.DISPONIBLE, 2000, new Color(0x2563EB),
                        List.of())
        );
    }

    /**
     * Banner de prueba (degradado de marca con figuras), generado con Java2D: no necesita archivos de imagen.
     * No lleva texto para no depender de las fuentes del sistema. Si algo falla, el evento se crea sin banner.
     */
    private static byte[] generarBanner(Color color) {
        try {
            int ancho = 1280;
            int alto = 720;
            BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = imagen.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Degradado del azul de marca al color del evento
            g.setPaint(new GradientPaint(0, 0, new Color(0x0A1547), ancho, alto, color));
            g.fillRect(0, 0, ancho, alto);

            // Círculos translúcidos
            g.setColor(new Color(255, 255, 255, 30));
            g.fillOval(ancho - 560, -220, 760, 760);
            g.fillOval(-240, alto - 300, 560, 560);
            g.setColor(new Color(255, 255, 255, 18));
            g.fillOval(ancho / 2 - 120, alto / 2 - 120, 240, 240);

            // Líneas diagonales tipo "ecualizador"
            g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 45));
            for (int i = 0; i < 9; i++) {
                int x = 760 + i * 46;
                int altura = 80 + (i * 37 % 160);
                g.drawLine(x, alto - 120, x, alto - 120 - altura);
            }
            g.dispose();

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            ImageIO.write(imagen, "jpg", salida);
            return salida.toByteArray();
        } catch (IOException | RuntimeException | LinkageError e) {
            log.warn("No se pudo generar el banner de prueba: {}", e.getMessage());
            return null;
        }
    }

    private void actualizarRecintoRock(Long organizadorId) {

        Evento evento = eventoRepository.findByOrganizadorId(organizadorId)
                .stream()
                .filter(e -> MapaRecinto.normalizar(e.getNombre())
                        .equals(MapaRecinto.normalizar("Rock en la Explanada")))
                .findFirst()
                .orElse(null);

        if (evento == null) {
            log.warn("No se encontró Rock en la Explanada para asociar su recinto.");
            return;
        }

        try {
            organizadorService.asociarRecintoAEventoExistente(
                    evento.getId(),
                    organizadorId,
                    "Estadio Konticket",
                    "Cd. Obregón, Sonora",
                    generarCroquis()
            );

            log.info("Se procesó la asociación del recinto de Rock en la Explanada.");

        } catch (RuntimeException e) {
            log.warn("No se pudo asociar el recinto de Rock en la Explanada: {}",
                    e.getMessage());
        }
    }

    private byte[] generarCroquis() {

        BufferedImage imagen = new BufferedImage(
                1000, 700, BufferedImage.TYPE_INT_RGB
        );

        Graphics2D g = imagen.createGraphics();

        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 1000, 700);

            g.setColor(Color.BLACK);
            g.setFont(new Font("Arial", Font.BOLD, 30));
            g.drawString("ESTADIO KONTICKET", 330, 55);

            // Escenario
            g.setColor(new Color(80, 80, 80));
            g.fillRoundRect(350, 100, 300, 75, 15, 15);

            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 22));
            g.drawString("ESCENARIO", 425, 145);

            // Zona VIP
            g.setColor(new Color(230, 190, 40));
            g.fillRoundRect(300, 190, 400, 65, 12, 12);

            g.setColor(Color.BLACK);
            g.drawString("PALCO VIP", 420, 230);

            // Zona Fan
            g.setColor(new Color(220, 80, 100));
            g.fillRoundRect(200, 275, 600, 100, 12, 12);

            g.setColor(Color.WHITE);
            g.drawString("ZONA FAN", 430, 330);

            // Zona Preferente
            g.setColor(new Color(60, 130, 210));
            g.fillRoundRect(100, 395, 800, 65, 12, 12);

            g.setColor(Color.WHITE);
            g.drawString("PREFERENTE", 420, 435);

            // Zona General
            g.setColor(new Color(70, 160, 100));
            g.fillRoundRect(100, 480, 800, 65, 12, 12);

            g.setColor(Color.WHITE);
            g.drawString("GENERAL", 440, 520);

            // Zona Fan Pie
            g.setColor(new Color(140, 100, 170));
            g.fillRoundRect(100, 565, 800, 65, 12, 12);

            g.setColor(Color.WHITE);
            g.drawString("ZONA FAN PIE", 410, 605);

        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            ImageIO.write(imagen, "jpg", salida);
            return salida.toByteArray();

        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el croquis.", e);
        }
    }
}
