package com.example.Proyecto_Eventos_Venta_Boletos.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.time.Duration;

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

    // Se comparte AuthenticationManager para el formulario web
    // y el endpoint REST de autenticación.
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {

        return config.getAuthenticationManager();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(
            JwtAuthenticationFilter filter) {

        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    // REQUISITO: Configuración mediante SecurityFilterChain
    // El inicio de sesión se valida contra administradores, organizadores y asistentes (ver UsuarioDetailsService)
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   UsuarioDetailsService usuarioDetailsService,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   JwtService jwtService) throws Exception {
        http
                .csrf(csrf ->csrf
                        .ignoringRequestMatchers("/api/v1/auth/login"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/organizador/**").hasRole("ORGANIZADOR") // Panel y eventos: solo organizadores
                        .requestMatchers("/admin/**").hasRole("ADMIN") // Panel de administración: solo administradores
                        .anyRequest().permitAll() // Permite las rutas públicas (catálogo, venta, login, registro, mis boletos)
                )
                .formLogin(form -> form
                        .loginPage("/user-login") // Vista de login (login-user.html)
                        .loginProcessingUrl("/login") // La ruta a la que el formulario hace POST
                        .usernameParameter("email") // Nombres de los campos del formulario
                        .passwordParameter("password")
                        .successHandler(redireccionSegunRol(jwtService)) // Admin -> dashboard, organizador -> panel, asistente -> mis boletos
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
                        .logoutSuccessUrl("/index")
                        .invalidateHttpSession(true)
                        .addLogoutHandler(
                                (request, response, authentication) ->
                                        borrarCookieJwt(request, response)
                        )
                        .permitAll()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        // NOTA: CSRF está habilitado por defecto en Spring Security en todas sus configuraciones base.
        // Al no agregar `.csrf(csrf -> csrf.disable())`, se cumple el requisito automáticamente.
        return http.build();
    }

    /**
     * Si el usuario venía de una página protegida, regresa a ella; si no, el administrador
     * va a su dashboard, el organizador a su panel y el asistente a sus boletos.
     */
    private SavedRequestAwareAuthenticationSuccessHandler redireccionSegunRol(
            JwtService jwtService) {

        return new SavedRequestAwareAuthenticationSuccessHandler() {

            @Override
            public void onAuthenticationSuccess(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Authentication authentication)
                    throws IOException, ServletException {

                // 1. Generar el token utilizando el correo del usuario.
                String token = jwtService.generateToken(
                        authentication.getName()
                );

                // 2. Crear una cookie que almacena el token.
                ResponseCookie cookie = ResponseCookie
                        .from(JwtService.COOKIE_NAME, token)

                        .httpOnly(true)

                        .secure(request.isSecure())

                        .sameSite("Lax")

                        .path("/")

                        .maxAge(Duration.ofMillis(
                                jwtService.getExpirationMillis()
                        ))

                        .build();

                // 3. Enviar la cookie al navegador.
                response.addHeader(
                        HttpHeaders.SET_COOKIE,
                        cookie.toString()
                );

                // 4. Ejecutar la redirección original.
                super.onAuthenticationSuccess(
                        request,
                        response,
                        authentication
                );
            }

            @Override
            protected String determineTargetUrl(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Authentication authentication) {

                if (tieneRol(authentication, "ROLE_ADMIN")) {
                    return "/admin/dashboard";
                }

                return tieneRol(authentication, "ROLE_ORGANIZADOR")
                        ? "/organizador/panel"
                        : "/mis-boletos";
            }
        };
    }

    private static boolean tieneRol(Authentication authentication, String rol) {
        return authentication.getAuthorities().stream().anyMatch(a -> rol.equals(a.getAuthority()));
    }

    private static void borrarCookieJwt(
            HttpServletRequest request,
            HttpServletResponse response) {

        ResponseCookie cookie = ResponseCookie
                .from(JwtService.COOKIE_NAME, "")

                .httpOnly(true)

                .secure(request.isSecure())

                .sameSite("Lax")

                .path("/")

                .maxAge(Duration.ZERO)

                .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );
    }


}

