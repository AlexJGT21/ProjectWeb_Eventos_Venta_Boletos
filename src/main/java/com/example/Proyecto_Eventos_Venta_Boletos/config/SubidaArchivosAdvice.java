package com.example.Proyecto_Eventos_Venta_Boletos.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

/**
 * Si el organizador sube una imagen más grande que el límite de application.properties (10 MB),
 * en lugar de la página de error se regresa al formulario con un mensaje.
 */
@ControllerAdvice
public class SubidaArchivosAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoMuyGrande(HttpServletRequest request, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage",
                "La imagen es demasiado grande. Sube un archivo de máximo 10 MB.");
        return "redirect:" + paginaAnterior(request);
    }

    // Regresa a la página de donde vino el formulario; solo se usa la ruta, para no redirigir a otro sitio
    private static String paginaAnterior(HttpServletRequest request) {
        String origen = request.getHeader("Referer");
        if (origen != null) {
            try {
                URI uri = URI.create(origen);
                if (uri.getRawPath() != null && uri.getRawPath().startsWith("/")) {
                    return uri.getRawPath() + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
                }
            } catch (IllegalArgumentException e) {
                // Referer inválido: se usa el panel
            }
        }
        return "/organizador/panel";
    }
}
