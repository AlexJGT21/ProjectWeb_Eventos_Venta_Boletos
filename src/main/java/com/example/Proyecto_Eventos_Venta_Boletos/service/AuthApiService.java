
package com.example.Proyecto_Eventos_Venta_Boletos.service;

import com.example.Proyecto_Eventos_Venta_Boletos.dto.AuthResponseDTO;
import com.example.Proyecto_Eventos_Venta_Boletos.dto.LoginRequestDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class AuthApiService {

    private final RestClient restClient;

    public AuthApiService(
            @Value("${api.base-url}") String apiBaseUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(apiBaseUrl)
                .build();
    }

    public AuthResponseDTO login(LoginRequestDTO request) {

        return restClient.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AuthResponseDTO.class);
    }
}
