/*
 * Catálogo de eventos (index.html)
 *
 *  1. Filtros: la etiqueta del precio cambia mientras se mueve el control y los filtros se aplican solos
 *  2. Carrusel: avanza solo cada 6 s, se pausa con el mouse encima y cuando la pestaña no está visible
 *     (BOM: setInterval, visibilitychange, matchMedia)
 *  3. Guardados: el botón "Guardar" recuerda los eventos en este navegador (BOM: localStorage)
 *     y "Mis guardados" muestra solo esos eventos
 */
document.addEventListener('DOMContentLoaded', function () {
    iniciarFiltros();
    iniciarCarrusel();
    iniciarGuardados();
});

// =====================================================================
// 1. Filtros
// =====================================================================

function iniciarFiltros() {
    const formulario = document.getElementById('form-filtros');
    if (!formulario) {
        return;
    }

    const controlPrecio = formulario.querySelector('.price-range-slider');
    const etiquetaPrecio = formulario.querySelector('.price-value');
    const PRECIO_SIN_LIMITE = 1500; // el máximo del control significa "sin límite" (igual que en el servidor)

    if (controlPrecio && etiquetaPrecio) {
        // Mientras se arrastra: solo cambia el texto
        controlPrecio.addEventListener('input', function () {
            const valor = parseInt(controlPrecio.value, 10);
            etiquetaPrecio.textContent = valor >= PRECIO_SIN_LIMITE
                ? 'Sin límite'
                : '$' + valor.toLocaleString('es-MX') + ' MXN';
        });
        // Al soltar: se aplica el filtro
        controlPrecio.addEventListener('change', function () {
            formulario.submit();
        });
    }

    // Géneros, fecha y disponibilidad se aplican en cuanto se elige una opción
    formulario.querySelectorAll('input[type="radio"]').forEach(function (opcion) {
        opcion.addEventListener('change', function () {
            formulario.submit();
        });
    });
}

// =====================================================================
// 2. Carrusel automático
// =====================================================================

function iniciarCarrusel() {
    const seccion = document.querySelector('.hero-slider-section');
    if (!seccion) {
        return;
    }
    const diapositivas = Array.from(seccion.querySelectorAll('.slider-radio'));
    if (diapositivas.length < 2) {
        return;
    }
    // Si el usuario pidió "reducir movimiento" en su sistema, el carrusel no avanza solo
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
        return;
    }

    const SEGUNDOS_POR_DIAPOSITIVA = 6;
    let temporizador = null;

    function siguienteDiapositiva() {
        const actual = diapositivas.findIndex(function (radio) {
            return radio.checked;
        });
        diapositivas[(actual + 1) % diapositivas.length].checked = true;
    }

    function reanudar() {
        pausar();
        temporizador = setInterval(siguienteDiapositiva, SEGUNDOS_POR_DIAPOSITIVA * 1000);
    }

    function pausar() {
        clearInterval(temporizador);
        temporizador = null;
    }

    // Con el mouse o el foco del teclado dentro del carrusel, no se mueve
    seccion.addEventListener('mouseenter', pausar);
    seccion.addEventListener('mouseleave', reanudar);
    seccion.addEventListener('focusin', pausar);
    seccion.addEventListener('focusout', reanudar);

    // Si el usuario cambia de pestaña se pausa, y al regresar continúa
    document.addEventListener('visibilitychange', function () {
        if (document.hidden) {
            pausar();
        } else {
            reanudar();
        }
    });

    reanudar();
}

// =====================================================================
// 3. Eventos guardados (localStorage)
// =====================================================================

const CLAVE_GUARDADOS = 'konticket-guardados';

// Lista de ids guardados. Si localStorage está bloqueado o tiene datos inválidos, se toma como vacía.
function leerGuardados() {
    try {
        const datos = JSON.parse(localStorage.getItem(CLAVE_GUARDADOS));
        return Array.isArray(datos) ? datos.map(String) : [];
    } catch (error) {
        return [];
    }
}

function escribirGuardados(ids) {
    try {
        localStorage.setItem(CLAVE_GUARDADOS, JSON.stringify(ids));
    } catch (error) {
        // Navegación privada o almacenamiento lleno: simplemente no se recuerda
    }
}

function iniciarGuardados() {
    const casillas = document.querySelectorAll('.save-checkbox[data-evento-id]');
    if (casillas.length === 0) {
        return;
    }
    const tarjetas = document.querySelectorAll('.event-card-item[data-evento-id]');
    const botonVerGuardados = document.getElementById('btn-ver-guardados');
    const contador = document.getElementById('contador-guardados');
    const mensajeSinGuardados = document.getElementById('sin-guardados');
    let soloGuardados = false;

    // Pinta todo según lo guardado: casillas marcadas, contador y tarjetas visibles
    function actualizarVista() {
        const guardados = leerGuardados();

        casillas.forEach(function (casilla) {
            casilla.checked = guardados.includes(casilla.dataset.eventoId);
            const etiqueta = casilla.closest('label');
            if (etiqueta) {
                etiqueta.title = casilla.checked ? 'Quitar de guardados' : 'Guardar evento';
                etiqueta.classList.toggle('guardado', casilla.checked);
            }
        });

        const guardadosEnLista = Array.from(tarjetas).filter(function (tarjeta) {
            return guardados.includes(tarjeta.dataset.eventoId);
        }).length;

        if (contador) {
            contador.textContent = guardadosEnLista;
        }
        if (botonVerGuardados) {
            botonVerGuardados.hidden = tarjetas.length === 0;
            botonVerGuardados.setAttribute('aria-pressed', String(soloGuardados));
            botonVerGuardados.classList.toggle('activo', soloGuardados);
        }
        tarjetas.forEach(function (tarjeta) {
            tarjeta.hidden = soloGuardados && !guardados.includes(tarjeta.dataset.eventoId);
        });
        if (mensajeSinGuardados) {
            mensajeSinGuardados.hidden = !(soloGuardados && guardadosEnLista === 0);
        }
    }

    casillas.forEach(function (casilla) {
        casilla.addEventListener('change', function () {
            const id = casilla.dataset.eventoId;
            const guardados = leerGuardados().filter(function (otroId) {
                return otroId !== id;
            });
            if (casilla.checked) {
                guardados.push(id);
            }
            escribirGuardados(guardados);
            actualizarVista(); // el mismo evento puede estar en el carrusel y en la cartelera
        });
    });

    if (botonVerGuardados) {
        botonVerGuardados.addEventListener('click', function () {
            soloGuardados = !soloGuardados;
            actualizarVista();
        });
    }

    // Si se guarda un evento en otra pestaña, esta se actualiza sola
    window.addEventListener('storage', function (evento) {
        if (evento.key === CLAVE_GUARDADOS) {
            actualizarVista();
        }
    });

    actualizarVista();
}
