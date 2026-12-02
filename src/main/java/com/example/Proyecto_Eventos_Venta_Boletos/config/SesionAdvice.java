package com.example.Proyecto_Eventos_Venta_Boletos.config;

import com.example.Proyecto_Eventos_Venta_Boletos.model.Administrador;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Asistente;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Organizador;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AdministradorRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.AsistenteRepository;
import com.example.Proyecto_Eventos_Venta_Boletos.repository.OrganizadorRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Datos de la sesión disponibles en todas las vistas, para que el header y el menú
 * lateral (fragmentos/header.html) sepan si hay alguien con sesión y si es administrador, organizador o asistente.
 */
@ControllerAdvice
public class SesionAdvice {

    private final AdministradorRepository administradorRepository;
    private final OrganizadorRepository organizadorRepository;
    private final AsistenteRepository asistenteRepository;

    public SesionAdvice(AdministradorRepository administradorRepository,
                        OrganizadorRepository organizadorRepository, AsistenteRepository asistenteRepository) {
        this.administradorRepository = administradorRepository;
        this.organizadorRepository = organizadorRepository;
        this.asistenteRepository = asistenteRepository;
    }

    private Authentication autenticacion() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return auth;
    }

    @ModelAttribute("sesionActiva")
    public boolean sesionActiva() {
        return autenticacion() != null;
    }

    // true si el usuario con sesión tiene el rol indicado (ADMIN, ORGANIZADOR o ASISTENTE)
    private boolean tieneRol(String rol) {
        Authentication auth = autenticacion();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + rol).equals(a.getAuthority()));
    }

    @ModelAttribute("esAdmin")
    public boolean esAdmin() {
        return tieneRol("ADMIN");
    }

    @ModelAttribute("esOrganizador")
    public boolean esOrganizador() {
        return tieneRol("ORGANIZADOR");
    }

    @ModelAttribute("esAsistente")
    public boolean esAsistente() {
        return tieneRol("ASISTENTE");
    }

    @ModelAttribute("usuarioCorreo")
    public String usuarioCorreo() {
        Authentication auth = autenticacion();
        return auth != null ? auth.getName() : null;
    }

    @ModelAttribute("usuarioNombre")
    public String usuarioNombre() {
        Authentication auth = autenticacion();
        if (auth == null) {
            return null;
        }
        return administradorRepository.findByCorreo(auth.getName())
                .map(Administrador::getNombre)
                .or(() -> organizadorRepository.findByCorreo(auth.getName()).map(Organizador::getNombre))
                .or(() -> asistenteRepository.findByCorreo(auth.getName()).map(Asistente::getNombre))
                .orElse(auth.getName());
    }
}
