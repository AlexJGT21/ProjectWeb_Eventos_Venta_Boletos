package com.example.Proyecto_Eventos_Venta_Boletos.controller;

import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.EstadoEventoENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.dto.CompraResumenDTO;
import com.example.Proyecto_Eventos_Venta_Boletos.dto.ResumenCompraDTO;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Compra;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Evento;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.EventoRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.service.AsistenteService;
import com.example.Proyecto_Eventos_Venta_Boletos.service.CompraService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.text.Normalizer;
import java.time.Duration;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
public class EventoController {

    // Estados que no se muestran en el catálogo público
    private static final List<EstadoEventoENUM> ESTADOS_OCULTOS =
            List.of(EstadoEventoENUM.CANCELADO, EstadoEventoENUM.PAUSADO);

    // Tiempo para completar el pago desde que se eligen los boletos (10 minutos, como Ticketmaster)
    private static final int SEGUNDOS_PARA_PAGAR = 10 * 60;
    private static final String MENSAJE_TIEMPO_AGOTADO =
            "Se agotó el tiempo para completar tu compra. Elige tus boletos de nuevo.";

    private final EventoRepository eventoRepository;
    private final CompraService compraService;
    private final AsistenteService asistenteService;

    public EventoController(EventoRepository eventoRepository, CompraService compraService,
                            AsistenteService asistenteService) {
        this.eventoRepository = eventoRepository;
        this.compraService = compraService;
        this.asistenteService = asistenteService;
    }

    @GetMapping("/user-login")
    public String login(@RequestParam(name = "error", required = false) String error,
                        @RequestParam(name = "registrado", required = false) String registrado,
                        @RequestParam(name = "correoActualizado", required = false) String correoActualizado,
                        Model model) {
        if (error != null) {
            model.addAttribute("errorMessage", "Correo o contraseña incorrectos.");
        } else if (registrado != null) {
            model.addAttribute("successMessage", "¡Tu cuenta se creó! Inicia sesión para ver tus boletos.");
        } else if (correoActualizado != null) {
            model.addAttribute("successMessage", "Actualizaste tu correo. Inicia sesión con el correo nuevo.");
        }
        return "login-user";
    }

    @GetMapping("/registro")
    public String registro() {
        return "registro";
    }

    // Crea la cuenta del asistente (la contraseña se guarda con BCrypt en AsistenteService)
    @PostMapping("/registro")
    public String registrarCuenta(@RequestParam("nombre") String nombre,
                                  @RequestParam("apellidos") String apellidos,
                                  @RequestParam("email") String email,
                                  @RequestParam("telefono") String telefono,
                                  @RequestParam("password") String password,
                                  @RequestParam("confirmPassword") String confirmPassword,
                                  RedirectAttributes redirectAttributes) {
        try {
            asistenteService.registrar(nombre, apellidos, email, telefono, password, confirmPassword);
        } catch (IllegalStateException e) {
            // Se regresan los datos escritos (menos las contraseñas) para no volver a capturarlos
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            redirectAttributes.addFlashAttribute("nombre", nombre);
            redirectAttributes.addFlashAttribute("apellidos", apellidos);
            redirectAttributes.addFlashAttribute("email", email);
            redirectAttributes.addFlashAttribute("telefono", telefono);
            return "redirect:/registro";
        }
        return "redirect:/user-login?registrado";
    }

    // Con sesión de asistente muestra sus compras; sin sesión, un buscador por correo + código de pedido
    @GetMapping("/mis-boletos")
    public String misBoletos(Model model, Authentication authentication) {
        boolean asistente = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ASISTENTE".equals(a.getAuthority()));

        List<CompraResumenDTO> compras = asistente ? compraService.comprasDe(authentication.getName()) : List.of();
        List<CompraResumenDTO> proximos = compras.stream().filter(c -> !c.isPasado())
                .sorted(Comparator.comparing(CompraResumenDTO::getFechaEvento))
                .toList();
        List<CompraResumenDTO> pasados = compras.stream().filter(CompraResumenDTO::isPasado).toList();

        // El pase digital muestra la compra del evento más cercano
        CompraResumenDTO destacado = proximos.isEmpty() ? null : proximos.get(0);
        compraService.agregarQr(destacado);

        model.addAttribute("vistaAsistente", asistente);
        model.addAttribute("proximos", proximos);
        model.addAttribute("pasados", pasados);
        model.addAttribute("destacado", destacado);
        // Recomendaciones: próximos eventos con boletos a la venta
        model.addAttribute("recomendados", eventoRepository
                .findByFechaHoraEventoAfterAndEstadoEventoNotInOrderByFechaHoraEventoAsc(LocalDateTime.now(), ESTADOS_OCULTOS)
                .stream().filter(Evento::isDisponible).limit(3).toList());
        return "misBoletos";
    }

    // Quien compró sin cuenta puede volver a ver su boleto con su correo y el código de pedido
    @PostMapping("/mis-boletos/buscar")
    public String buscarCompra(@RequestParam("email") String email,
                               @RequestParam("codigoPedido") String codigoPedido,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        Long compraId = compraService.buscarCompra(email, codigoPedido).orElse(null);
        if (compraId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "No encontramos una compra con ese correo y código de pedido.");
            redirectAttributes.addFlashAttribute("emailBuscado", email);
            return "redirect:/mis-boletos";
        }
        recordarCompra(session, compraId);
        return "redirect:/confirmacion-compra?id=" + compraId;
    }

    // Compras que esta sesión puede ver en la confirmación
    private static void recordarCompra(HttpSession session, Long compraId) {
        @SuppressWarnings("unchecked")
        Set<Long> compras = (Set<Long>) session.getAttribute("comprasRealizadas");
        if (compras == null) {
            compras = new HashSet<>();
        }
        compras.add(compraId);
        session.setAttribute("comprasRealizadas", compras);
    }

    // NOTA: El panel del organizador (con métricas y datos reales) y el formulario de
    // creación de eventos ahora viven exclusivamente en OrganizadorController, bajo
    // /organizador/panel y /organizador/evento/nuevo, respaldados por OrganizadorService
    // y la base de datos. Las rutas duplicadas que existían aquí (/panel-organizador,
    // /formEvento, /guardar-evento) se eliminaron porque mostraban siempre datos vacíos
    // o ficticios y chocaban con las rutas reales del organizador.

    // Las rutas anteriores redirigen a las nuevas para no romper enlaces ni marcadores
    @GetMapping("/panel-organizador")
    public String redirigirPanelOrganizador() {
        return "redirect:/organizador/panel";
    }

    @GetMapping("/formEvento")
    public String redirigirFormEvento() {
        return "redirect:/organizador/evento/nuevo";
    }

    @GetMapping({"/", "/index", "/eventos"})
    public String catalogoEventos(
            @RequestParam(name = "categoria", required = false, defaultValue = "Todos") String categoria,
            @RequestParam(name = "tiempo", required = false, defaultValue = "Todos") String tiempo,
            @RequestParam(name = "precioMax", required = false, defaultValue = "1500") Double precioMax,
            @RequestParam(name = "disponibilidad", required = false, defaultValue = "Todos") String disponibilidad,
            @RequestParam(name = "q", required = false) String q,
            Model model,
            HttpSession session) {

        // Eventos reales guardados por los organizadores (futuros y no cancelados/pausados)
        List<Evento> todosLosEventos = eventoRepository
                .findByFechaHoraEventoAfterAndEstadoEventoNotInOrderByFechaHoraEventoAsc(LocalDateTime.now(), ESTADOS_OCULTOS);
        String busqueda = normalizar(q);

        // Filtrado dinámico mediante Java Streams según los parámetros recibidos por GET
        List<Evento> eventosFiltrados = todosLosEventos.stream()
                // 1. Filtro por Categoría / Género
                .filter(e -> categoria.equalsIgnoreCase("Todos") || e.getCategoria().equalsIgnoreCase(categoria))
                // 2. Filtro por Precio Máximo (compara si el precio mínimo del evento está dentro del rango)
                // (el máximo del control deslizante, 1500, significa "sin límite")
                .filter(e -> precioMax >= 1500 || e.getPrecioMinimo() <= precioMax)
                // 3. Filtro por Disponibilidad
                .filter(e -> {
                    if ("disponibles".equalsIgnoreCase(disponibilidad)) return e.isDisponible();
                    // Agotado = tenía boletos y ya no quedan (los eventos sin boletos todavía no cuentan)
                    if ("agotados".equalsIgnoreCase(disponibilidad)) return e.isConBoletos() && !e.isDisponible();
                    return true; // "Todos"
                })
                // 4. Filtro por Tiempo
                .filter(e -> {
                    if ("Hoy".equalsIgnoreCase(tiempo)) {
                        return e.getFechaHoraEvento().toLocalDate().isEqual(LocalDateTime.now().toLocalDate());
                    } else if ("FinDeSemana".equalsIgnoreCase(tiempo)) {
                        // De viernes a domingo de esta semana (si hoy es sábado o domingo, el fin de semana en curso)
                        LocalDate domingo = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
                        LocalDate viernes = domingo.minusDays(2);
                        LocalDate fecha = e.getFechaHoraEvento().toLocalDate();
                        return !fecha.isBefore(viernes) && !fecha.isAfter(domingo);
                    } else if ("ProximoMes".equalsIgnoreCase(tiempo)) {
                        return e.getFechaHoraEvento().isBefore(LocalDateTime.now().plusMonths(1));
                    }
                    return true; // "Todos"
                })
                // 5. Búsqueda del header (nombre, descripción, categoría o lugar)
                .filter(e -> busqueda.isEmpty()
                        || contiene(e.getNombre(), busqueda)
                        || contiene(e.getDescripcion(), busqueda)
                        || contiene(e.getCategoria(), busqueda)
                        || contiene(e.getLugar(), busqueda))
                .collect(Collectors.toList());

        // Atributos pasados a la plantilla HTML
        model.addAttribute("tituloPagina", busqueda.isEmpty()
                ? "Catálogo de Eventos Locales"
                : "Resultados para \"" + q.trim() + "\"");
        model.addAttribute("eventos", eventosFiltrados);
        // Carrusel: los 3 próximos eventos con boletos a la venta (o los 3 próximos si ninguno tiene)
        List<Evento> conBoletos = todosLosEventos.stream().filter(Evento::isDisponible).limit(3).toList();
        model.addAttribute("destacados", conBoletos.isEmpty()
                ? todosLosEventos.stream().limit(3).toList()
                : conBoletos);

        // Mantenimiento del estado de los filtros seleccionados en el HTML
        model.addAttribute("categoriaSeleccionada", categoria);
        model.addAttribute("tiempoSeleccionado", tiempo);
        model.addAttribute("precioMaxSeleccionado", precioMax);
        model.addAttribute("disponibilidadSeleccionada", disponibilidad);

        // Guardamos información opcional en la sesión
        session.setAttribute("moduloActual", "Venta de Boletos Locales");

        return "index";
    }

    // Minúsculas y sin acentos, para que "musica" encuentre "Música"
    private static String normalizar(String texto) {
        if (texto == null) return "";
        String sinAcentos = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT);
    }

    private static boolean contiene(String texto, String busqueda) {
        return texto != null && normalizar(texto).contains(busqueda);
    }

    /**
     * Sugerencias del buscador del header mientras se escribe (las pide comun.js con fetch).
     * Devuelve JSON con hasta 6 próximos eventos cuyo nombre, lugar o categoría contienen el texto.
     */
    @GetMapping("/api/eventos/sugerencias")
    @ResponseBody
    public List<Map<String, Object>> sugerencias(@RequestParam(name = "q", defaultValue = "") String q) {
        String busqueda = normalizar(q);
        if (busqueda.length() < 2) {
            return List.of();
        }
        return eventoRepository
                .findByFechaHoraEventoAfterAndEstadoEventoNotInOrderByFechaHoraEventoAsc(LocalDateTime.now(), ESTADOS_OCULTOS)
                .stream()
                .filter(e -> contiene(e.getNombre(), busqueda) || contiene(e.getLugar(), busqueda)
                        || contiene(e.getCategoria(), busqueda))
                .limit(6)
                .map(e -> {
                    Map<String, Object> sugerencia = new LinkedHashMap<>();
                    sugerencia.put("id", e.getId());
                    sugerencia.put("nombre", e.getNombre());
                    sugerencia.put("lugar", e.getLugar());
                    sugerencia.put("fecha", e.getFechaCorta());
                    sugerencia.put("disponible", e.isDisponible());
                    return sugerencia;
                })
                .toList();
    }

    // Ayuda, términos y privacidad (los enlaces del pie de página y del menú)
    @GetMapping("/ayuda")
    public String ayuda() {
        return "ayuda";
    }

    // Busca un evento real por su id (llega como texto desde los formularios)
    private Evento buscarEvento(String eventoId) {
        try {
            return eventoId == null ? null : eventoRepository.findById(Long.parseLong(eventoId.trim())).orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // Banner del evento guardado en la base de datos
    @GetMapping("/eventos/{id}/imagen")
    public ResponseEntity<byte[]> imagenEvento(@PathVariable Long id) {
        Evento evento = eventoRepository.findById(id).orElse(null);
        if (evento == null || evento.getImagenEvento() == null || evento.getImagenEvento().length == 0) {
            return ResponseEntity.notFound().build();
        }
        return respuestaImagen(evento.getImagenEvento());
    }

    // Croquis del recinto subido por el organizador (opcional)
    @GetMapping("/eventos/{id}/croquis")
    public ResponseEntity<byte[]> croquisEvento(@PathVariable Long id) {
        Evento evento = eventoRepository.findById(id).orElse(null);
        if (evento == null || evento.getCroquis() == null || evento.getCroquis().length == 0) {
            return ResponseEntity.notFound().build();
        }
        return respuestaImagen(evento.getCroquis());
    }

    // Detecta el formato por los primeros bytes del archivo
    /**
     * Responde la imagen con caché: el navegador la guarda 1 hora y después solo pregunta si cambió.
     * Con el ETag, Spring responde 304 (sin volver a mandar la imagen) cuando el navegador ya la tiene.
     */
    private static ResponseEntity<byte[]> respuestaImagen(byte[] imagen) {
        String etiqueta = "\"" + Integer.toHexString(Arrays.hashCode(imagen)) + "-" + imagen.length + "\"";
        CacheControl cache = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();
        MediaType tipo = MediaType.IMAGE_JPEG;
        if (imagen.length > 3 && (imagen[0] & 0xFF) == 0x89 && imagen[1] == 'P') tipo = MediaType.IMAGE_PNG;
        else if (imagen.length > 3 && imagen[0] == 'G' && imagen[1] == 'I') tipo = MediaType.IMAGE_GIF;
        else if (imagen.length > 11 && imagen[0] == 'R' && imagen[8] == 'W') tipo = MediaType.parseMediaType("image/webp");
        return ResponseEntity.ok().contentType(tipo).eTag(etiqueta).cacheControl(cache).body(imagen);
    }

    @GetMapping("/venta-boletos")
    public String ventaBoletos(@RequestParam(name = "id", required = false) String eventoId,
                               @RequestParam(name = "zona", required = false) String zona,
                               @RequestParam(name = "asientos", required = false) String asientos,
                               @RequestParam(name = "expirado", required = false) String expirado,
                               Model model) {

        // Buscamos el evento seleccionado por su ID en la base de datos
        Evento eventoSeleccionado = buscarEvento(eventoId);
        if (eventoSeleccionado == null) {
            return "redirect:/eventos";
        }

        model.addAttribute("evento", eventoSeleccionado);
        // Zonas del mapa (o tipos de boleto) con precio, disponibilidad y asientos ocupados reales
        model.addAttribute("opciones", compraService.opcionesDeVenta(eventoSeleccionado));
        model.addAttribute("usaMapa", compraService.usaMapa(eventoSeleccionado));
        model.addAttribute("maximoPorCompra", CompraService.MAXIMO_POR_COMPRA);
        // Permite recargar o compartir la URL con la zona y los asientos ya elegidos
        model.addAttribute("zonaInicial", zona != null ? zona.trim().toUpperCase(Locale.ROOT) : "");
        model.addAttribute("asientosIniciales", asientos != null ? asientos.trim() : "");
        // form-compra.js manda aquí (?expirado) cuando se acaba el tiempo para pagar
        if (expirado != null && !model.containsAttribute("errorMessage")) {
            model.addAttribute("errorMessage", MENSAJE_TIEMPO_AGOTADO);
        }

        return "ventaBoletos";
    }

    // Paso 1: Recibir selección de mapa de asientos -> Ir al Formulario de Pago
    // Solo llega QUÉ se quiere comprar; el precio y el total los calcula CompraService.
    @PostMapping("/form-compra")
    public String procesarSeleccionAsientos(
            @RequestParam("eventoId") Long eventoId,
            @RequestParam(value = "tipoId", required = false) Long tipoId,
            @RequestParam(value = "asientos", required = false) String asientos,
            @RequestParam(value = "cantidad", required = false) Integer cantidad,
            Model model,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        if (tipoId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Selecciona una zona o tipo de boleto.");
            return "redirect:/venta-boletos?id=" + eventoId;
        }

        ResumenCompraDTO resumen;
        try {
            resumen = compraService.cotizar(eventoId, tipoId, asientos, cantidad);
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/venta-boletos?id=" + eventoId;
        }

        // Guardar la selección en la sesión HTTP (solo ids y asientos, no entidades)
        session.setAttribute("eventoId", eventoId);
        session.setAttribute("tipoId", tipoId);
        session.setAttribute("asientos", String.join(",", resumen.getAsientos()));
        session.setAttribute("cantidad", resumen.getCantidad());
        // Desde aquí corre el tiempo para pagar (el temporizador de form-compra.js usa el mismo límite)
        session.setAttribute("inicioPago", System.currentTimeMillis());

        model.addAttribute("resumen", resumen);
        model.addAttribute("evento", resumen.getEvento());
        model.addAttribute("segundosParaPagar", SEGUNDOS_PARA_PAGAR);
        return "formCompraBoletos";
    }

    // Paso 2: Recibir los datos del cliente -> registrar la compra en la base de datos
    @PostMapping("/procesar-pago")
    public String procesarPago(
            @RequestParam("fullName") String fullName,
            @RequestParam("firstLastName") String firstLastName,
            @RequestParam(value = "secondLastName", required = false) String secondLastName,
            @RequestParam("phone") String phone,
            @RequestParam("email") String email,
            @RequestParam(value = "paymentMethod", defaultValue = "Tarjeta de Crédito / Débito") String paymentMethod,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        // Recuperar la selección guardada en el paso anterior
        Long eventoId = (Long) session.getAttribute("eventoId");
        Long tipoId = (Long) session.getAttribute("tipoId");
        String asientos = (String) session.getAttribute("asientos");
        Integer cantidad = (Integer) session.getAttribute("cantidad");

        if (eventoId == null || tipoId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Tu selección expiró, elige tus boletos de nuevo.");
            return "redirect:/eventos";
        }

        // El servidor también revisa el tiempo (el temporizador del navegador se puede saltar).
        // Se dan unos segundos de margen por lo que tarda en llegar el formulario.
        Long inicioPago = (Long) session.getAttribute("inicioPago");
        long limiteMilis = (SEGUNDOS_PARA_PAGAR + 15) * 1000L;
        if (inicioPago == null || System.currentTimeMillis() - inicioPago > limiteMilis) {
            session.removeAttribute("tipoId");
            session.removeAttribute("asientos");
            session.removeAttribute("cantidad");
            session.removeAttribute("inicioPago");
            redirectAttributes.addFlashAttribute("errorMessage", MENSAJE_TIEMPO_AGOTADO);
            return "redirect:/venta-boletos?id=" + eventoId;
        }

        String nombreCompleto = fullName.trim() + " " + firstLastName.trim() +
                (secondLastName != null && !secondLastName.isBlank() ? " " + secondLastName.trim() : "");

        Compra compra;
        try {
            compra = compraService.registrarCompra(eventoId, tipoId, asientos, cantidad,
                    nombreCompleto, email, phone, paymentMethod);
        } catch (IllegalStateException e) {
            // Por ejemplo: alguien más compró el asiento mientras se llenaba el formulario
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/venta-boletos?id=" + eventoId;
        }

        // La selección ya se usó; se recuerdan las compras de esta sesión para poder ver su confirmación
        session.removeAttribute("tipoId");
        session.removeAttribute("asientos");
        session.removeAttribute("cantidad");
        session.removeAttribute("inicioPago");
        recordarCompra(session, compra.getId());

        // Redirección para que recargar la página no repita el cobro
        return "redirect:/confirmacion-compra?id=" + compra.getId();
    }

    // Paso 3: Confirmación con los datos guardados de la compra
    @GetMapping("/confirmacion-compra")
    public String confirmacionCompra(@RequestParam("id") Long compraId, Model model, HttpSession session,
                                     Principal principal) {
        @SuppressWarnings("unchecked")
        Set<Long> compras = (Set<Long>) session.getAttribute("comprasRealizadas");
        // Solo quien hizo la compra (en esta sesión, o el asistente dueño con su cuenta) puede ver sus datos
        boolean deEstaSesion = compras != null && compras.contains(compraId);
        boolean esDelUsuario = principal != null && compraService.perteneceA(compraId, principal.getName());
        if (!deEstaSesion && !esDelUsuario) {
            return "redirect:/mis-boletos";
        }
        model.addAllAttributes(compraService.datosConfirmacion(compraId));
        return "confirmacionPago";
    }

}
