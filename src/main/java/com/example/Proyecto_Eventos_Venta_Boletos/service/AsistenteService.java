package com.example.Proyecto_Eventos_Venta_Boletos.service;

import com.example.Proyecto_Eventos_Venta_Boletos.model.Asistente;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AdministradorRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AsistenteRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.OrganizadorRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Registro de cuentas de asistentes (compradores). La contraseña se guarda cifrada con BCrypt.
 */
@Service
public class AsistenteService {

    private static final int LARGO_MAXIMO_NOMBRE = 50; // mismo largo que la columna "nombre"

    private final AsistenteRepository asistenteRepository;
    private final OrganizadorRepository organizadorRepository;
    private final AdministradorRepository administradorRepository;
    private final PasswordEncoder passwordEncoder;

    public AsistenteService(AsistenteRepository asistenteRepository, OrganizadorRepository organizadorRepository,
                            AdministradorRepository administradorRepository, PasswordEncoder passwordEncoder) {
        this.asistenteRepository = asistenteRepository;
        this.organizadorRepository = organizadorRepository;
        this.administradorRepository = administradorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Crea la cuenta del asistente. Si la persona ya había comprado sin registrarse, su registro
     * de asistente ya existe (se creó con la compra): se activa y conserva sus boletos.
     * Las reglas que no se cumplen lanzan IllegalStateException con el mensaje para el formulario.
     */
    @Transactional
    public Asistente registrar(String nombre, String apellidos, String correo, String telefono,
                               String contrasenia, String confirmarContrasenia) {
        String nombreCompleto = (limpiar(nombre) + " " + limpiar(apellidos)).trim().replaceAll("\\s+", " ");
        String correoNormalizado = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        String telefonoLimpio = telefono == null ? "" : telefono.replaceAll("[\\s()-]", "");

        if (limpiar(nombre).length() < 2 || limpiar(apellidos).length() < 2) {
            throw new IllegalStateException("Escribe tu nombre y tus apellidos.");
        }
        if (nombreCompleto.length() > LARGO_MAXIMO_NOMBRE) {
            throw new IllegalStateException("El nombre completo no puede pasar de " + LARGO_MAXIMO_NOMBRE + " caracteres.");
        }
        if (!correoNormalizado.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalStateException("El correo electrónico no es válido.");
        }
        if (!telefonoLimpio.matches("^\\+?[0-9]{10,13}$")) {
            throw new IllegalStateException("Escribe un teléfono de 10 dígitos.");
        }
        if (contrasenia == null || contrasenia.length() < 8 || contrasenia.length() > 64) {
            throw new IllegalStateException("La contraseña debe tener entre 8 y 64 caracteres.");
        }
        if (!contrasenia.equals(confirmarContrasenia)) {
            throw new IllegalStateException("Las contraseñas no coinciden.");
        }
        if (organizadorRepository.findByCorreo(correoNormalizado).isPresent()
                || administradorRepository.existsByCorreo(correoNormalizado)) {
            throw new IllegalStateException("Ese correo ya está registrado. Inicia sesión.");
        }

        // Si ya compró antes sin cuenta, se reutiliza su registro; si ya tiene cuenta, no se vuelve a crear
        Asistente asistente = asistenteRepository.findByCorreo(correoNormalizado).orElseGet(Asistente::new);
        if (asistente.isCuentaActiva()) {
            throw new IllegalStateException("Ya existe una cuenta con ese correo. Inicia sesión.");
        }

        asistente.setNombre(nombreCompleto);
        asistente.setCorreo(correoNormalizado);
        asistente.setTelefono(telefonoLimpio);
        asistente.setContrasenia(passwordEncoder.encode(contrasenia)); // BCrypt
        asistente.setRegistrado(true);
        return asistenteRepository.save(asistente);
    }

    private static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }
}
