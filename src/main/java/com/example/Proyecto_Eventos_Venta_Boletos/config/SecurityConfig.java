package com.example.Proyecto_Eventos_Venta_Boletos.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Llave con la que se firma la cookie de "Recordar mi sesión"
    private static final String LLAVE_RECORDAR_SESION = "konticket-recordar-sesion";

    // REQUISITO: Las contraseñas deben almacenarse cifradas con BCrypt, nunca en texto plano
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // REQUISITO: Configuración mediante SecurityFilterChain
    // El inicio de sesión se valida contra administradores, organizadores y asistentes (ver UsuarioDetailsService)
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UsuarioDetailsService usuarioDetailsService) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/organizador/**").hasRole("ORGANIZADOR") // Panel y eventos: solo organizadores
                        .requestMatchers("/admin/**").hasRole("ADMIN") // Panel de administración: solo administradores
                        .anyRequest().permitAll() // Permite las rutas públicas (catálogo, venta, login, registro, mis boletos)
                )
                .formLogin(form -> form
                        .loginPage("/user-login") // Vista de login (login-user.html)
                        .loginProcessingUrl("/login") // La ruta a la que el formulario hace POST
                        .usernameParameter("email") // Nombres de los campos del formulario
                        .passwordParameter("password")
                        .successHandler(redireccionSegunRol()) // Admin -> dashboard, organizador -> panel, asistente -> mis boletos
                        .failureUrl("/user-login?error")
                        .permitAll()
                )
                // Casilla "¿Recordar mi sesión?" del login (name="remember")
                .rememberMe(recordar -> recordar
                        .key(LLAVE_RECORDAR_SESION)
                        .rememberMeParameter("remember")
                        .tokenValiditySeconds(14 * 24 * 60 * 60) // 14 días
                        .userDetailsService(usuarioDetailsService)
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/index") // Redirección al catálogo tras salir
                        .invalidateHttpSession(true) // Cierre de sesión con invalidación de la sesión HTTP
                        .permitAll()
                );

        // NOTA: CSRF está habilitado por defecto en Spring Security en todas sus configuraciones base.
        // Al no agregar `.csrf(csrf -> csrf.disable())`, se cumple el requisito automáticamente.
        return http.build();
    }

    /**
     * Si el usuario venía de una página protegida, regresa a ella; si no, el administrador
     * va a su dashboard, el organizador a su panel y el asistente a sus boletos.
     */
    private SavedRequestAwareAuthenticationSuccessHandler redireccionSegunRol() {
        return new SavedRequestAwareAuthenticationSuccessHandler() {
            @Override
            protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                                                Authentication authentication) {
                if (tieneRol(authentication, "ROLE_ADMIN")) {
                    return "/admin/dashboard";
                }
                return tieneRol(authentication, "ROLE_ORGANIZADOR") ? "/organizador/panel" : "/mis-boletos";
            }
        };
    }

    private static boolean tieneRol(Authentication authentication, String rol) {
        return authentication.getAuthorities().stream().anyMatch(a -> rol.equals(a.getAuthority()));
    }
}
