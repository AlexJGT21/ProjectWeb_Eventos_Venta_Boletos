/*
 * Detalle del evento en la página de venta (ventaBoletos.html)
 *
 *  1. Cuenta regresiva: "Faltan 12 días", "Es mañana", "Hoy · faltan 2 h 15 min" (se actualiza cada minuto)
 *  2. Compartir: abre el menú de compartir del sistema (navigator.share) o copia el enlace
 *     al portapapeles (navigator.clipboard). Ambos son parte del BOM (objeto navigator).
 */
document.addEventListener('DOMContentLoaded', function () {
    iniciarCuentaRegresiva();
    iniciarCompartir();
});

// =====================================================================
// 1. Cuenta regresiva
// =====================================================================

function iniciarCuentaRegresiva() {
    const elemento = document.getElementById('cuenta-regresiva');
    if (!elemento || !elemento.dataset.fecha) {
        return;
    }
    // La fecha llega como "2026-12-05T20:30" (sin zona horaria): el navegador la toma como hora local
    const fechaEvento = new Date(elemento.dataset.fecha);
    if (isNaN(fechaEvento.getTime())) {
        return;
    }

    function actualizar() {
        const ahora = new Date();
        const milisegundosRestantes = fechaEvento - ahora;
        let texto;
        let esPronto = false;

        if (milisegundosRestantes <= 0) {
            texto = 'Este evento ya comenzó';
        } else {
            // Días de calendario (no bloques de 24 h): un evento de mañana a las 9 am "es mañana"
            const hoy = new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate());
            const diaDelEvento = new Date(fechaEvento.getFullYear(), fechaEvento.getMonth(), fechaEvento.getDate());
            const dias = Math.round((diaDelEvento - hoy) / (24 * 60 * 60 * 1000));

            if (dias === 0) {
                const minutosTotales = Math.floor(milisegundosRestantes / 60000);
                const horas = Math.floor(minutosTotales / 60);
                const minutos = minutosTotales % 60;
                texto = minutosTotales < 1
                    ? 'Hoy · empieza en menos de un minuto'
                    : 'Hoy · faltan ' + (horas > 0 ? horas + ' h ' : '') + minutos + ' min';
                esPronto = true;
            } else if (dias === 1) {
                texto = 'Es mañana';
                esPronto = true;
            } else {
                texto = 'Faltan ' + dias + ' días';
            }
        }

        elemento.textContent = '⏳ ' + texto;
        elemento.classList.toggle('cuenta-pronto', esPronto);
        elemento.hidden = false;
    }

    actualizar();
    setInterval(actualizar, 60 * 1000);
}

// =====================================================================
// 2. Compartir el evento
// =====================================================================

function iniciarCompartir() {
    const boton = document.getElementById('btn-compartir');
    const aviso = document.getElementById('aviso-compartir');
    if (!boton) {
        return;
    }
    // Enlace limpio del evento (sin la zona ni los asientos que la persona eligió)
    const enlace = new URL(boton.dataset.url, window.location.href).href;
    let temporizadorAviso = null;

    boton.addEventListener('click', async function () {
        // 1) Menú de compartir del sistema (WhatsApp, mensajes, etc.), disponible sobre todo en celulares
        if (navigator.share) {
            try {
                await navigator.share({ title: boton.dataset.titulo, text: boton.dataset.texto, url: enlace });
                return;
            } catch (error) {
                if (error.name === 'AbortError') {
                    return; // el usuario cerró el menú sin compartir
                }
            }
        }

        // 2) Copiar el enlace al portapapeles
        try {
            await navigator.clipboard.writeText(enlace);
            mostrarAviso('¡Enlace copiado! Pégalo donde quieras compartirlo.');
        } catch (error) {
            // Sin permiso para el portapapeles: se muestra el enlace para copiarlo a mano
            window.prompt('Copia este enlace para compartir el evento:', enlace);
        }
    });

    function mostrarAviso(texto) {
        if (!aviso) {
            return;
        }
        aviso.textContent = texto;
        aviso.classList.add('visible');
        clearTimeout(temporizadorAviso);
        temporizadorAviso = setTimeout(function () {
            aviso.classList.remove('visible');
            aviso.textContent = '';
        }, 3000);
    }
}
