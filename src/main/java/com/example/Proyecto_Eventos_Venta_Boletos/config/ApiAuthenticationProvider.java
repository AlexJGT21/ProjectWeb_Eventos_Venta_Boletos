
package com.example.Proyecto_Eventos_Venta_Boletos.config;

import com.example.Proyecto_Eventos_Venta_Boletos.dto.AuthResponseDTO;
import com.example.Proyecto_Eventos_Venta_Boletos.dto.LoginRequestDTO;
import com.example.Proyecto_Eventos_Venta_Boletos.service.AuthApiService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

@Component
public class ApiAuthenticationProvider implements AuthenticationProvider {

    private final AuthApiService authApiService;

    public ApiAuthenticationProvider(AuthApiService authApiService) {
        this.authApiService = authApiService;
    }

    @Override
    public Authentication authenticate(Authentication authentication)
            throws AuthenticationException {

        LoginRequestDTO request = new LoginRequestDTO();
        request.setEmail(authentication.getName());
        request.setPassword(authentication.getCredentials().toString());

        try {
            AuthResponseDTO response = authApiService.login(request);

            if (response == null ||
                    response.getToken() == null ||
                    response.getRol() == null ||
                    response.getEmail() == null) {
                throw new AuthenticationServiceException("La API devolvió una respuesta de autenticación incompleta");
            }

            UsernamePasswordAuthenticationToken resultado =
                    UsernamePasswordAuthenticationToken.authenticated(
                            response.getEmail(),
                            null,
                            List.of(new SimpleGrantedAuthority(response.getRol())));

            // Conservamos la respuesta para utilizar el JWT en el siguiente paso.
            resultado.setDetails(response);

            return resultado;

        } catch (RestClientResponseException e) {
            throw new BadCredentialsException("Credenciales inválidas");

        } catch (ResourceAccessException e) {
            throw new AuthenticationServiceException("No fue posible conectar con Konticket-API",e);
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class
                .isAssignableFrom(authentication);
    }
}
