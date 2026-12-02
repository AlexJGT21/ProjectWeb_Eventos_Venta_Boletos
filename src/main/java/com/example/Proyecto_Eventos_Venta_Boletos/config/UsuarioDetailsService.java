package com.example.Proyecto_Eventos_Venta_Boletos.config;

import com.example.Proyecto_Eventos_Venta_Boletos.model.Administrador;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Asistente;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Organizador;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AdministradorRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AsistenteRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.OrganizadorRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

/**
 * Le dice a Spring Security cómo buscar a un usuario al iniciar sesión.
 * El correo es el usuario y la contraseña está guardada con BCrypt.
 *   - Administradores (tabla administradores) -> rol ADMIN
 *   - Organizadores (tabla organizadores)  -> rol ORGANIZADOR
 *   - Asistentes registrados (tabla asistentes) -> rol ASISTENTE
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final AdministradorRepository administradorRepository;
    private final OrganizadorRepository organizadorRepository;
    private final AsistenteRepository asistenteRepository;

    public UsuarioDetailsService(AdministradorRepository administradorRepository,
                                 OrganizadorRepository organizadorRepository,
                                 AsistenteRepository asistenteRepository) {
        this.administradorRepository = administradorRepository;
        this.organizadorRepository = organizadorRepository;
        this.asistenteRepository = asistenteRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String correo) throws UsernameNotFoundException {
        String correoLimpio = correo == null ? "" : correo.trim();

        // Los correos de los administradores se guardan en minúsculas (ver AdminService)
        Optional<Administrador> administrador = administradorRepository.findByCorreo(correoLimpio.toLowerCase(Locale.ROOT));
        if (administrador.isPresent()) {
            Administrador a = administrador.get();
            if (a.getContrasenia() == null || a.getContrasenia().isBlank()) {
                throw new UsernameNotFoundException("El administrador no tiene contraseña registrada");
            }
            return User.withUsername(a.getCorreo())
                    .password(a.getContrasenia())
                    .roles("ADMIN")
                    .build();
        }

        Optional<Organizador> organizador = organizadorRepository.findByCorreo(correoLimpio);
        if (organizador.isPresent()) {
            Organizador o = organizador.get();
            if (o.getContrasenia() == null || o.getContrasenia().isBlank()) {
                throw new UsernameNotFoundException("El organizador no tiene contraseña registrada");
            }
            return User.withUsername(o.getCorreo())
                    .password(o.getContrasenia())
                    .roles("ORGANIZADOR")
                    .build();
        }

        // Los correos de los asistentes se guardan en minúsculas
        Asistente asistente = asistenteRepository.findByCorreo(correoLimpio.toLowerCase(Locale.ROOT))
                .filter(Asistente::isCuentaActiva)
                .orElseThrow(() -> new UsernameNotFoundException("No existe una cuenta con ese correo"));

        return User.withUsername(asistente.getCorreo())
                .password(asistente.getContrasenia())
                .roles("ASISTENTE")
                .build();
    }
}
