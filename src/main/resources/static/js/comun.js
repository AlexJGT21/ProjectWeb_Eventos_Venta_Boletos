/*
 * Comportamiento común de las páginas que usan el header (fragmentos/header.html)
 *
 *  1. Menú lateral: se cierra con la tecla Esc
 *  2. Buscador: sugerencias de eventos mientras se escribe (fetch a /api/eventos/sugerencias)
 *  3. Confirmaciones: un botón o formulario con data-confirmar="mensaje" pide confirmar antes de enviar (BOM: confirm)
 *  4. Ayuda: si la dirección trae #pregunta (ej. /ayuda#contrasena), abre esa pregunta
 */
document.addEventListener('DOMContentLoaded', function () {
    iniciarMenuLateral();
    iniciarBuscador();
    iniciarConfirmaciones();
    abrirPreguntaDeLaUrl();
    window.addEventListener('hashchange', abrirPreguntaDeLaUrl);
});

// =====================================================================
// 1. Menú lateral
// =====================================================================

// El menú se abre con un checkbox oculto (#profile-menu-toggle); Esc lo desmarca y el menú se cierra
function iniciarMenuLateral() {
    const interruptorMenu = document.getElementById('profile-menu-toggle');
    if (!interruptorMenu) {
        return;
    }
    document.addEventListener('keydown', function (evento) {
        if (evento.key === 'Escape' && interruptorMenu.checked) {
            interruptorMenu.checked = false;
        }
    });
}

// =====================================================================
// 2. Sugerencias del buscador
// =====================================================================

function iniciarBuscador() {
    const formulario = document.querySelector('.buscador[data-url-sugerencias]');
    if (!formulario) {
        return;
    }
    const campo = formulario.querySelector('.input-buscador');
    const urlSugerencias = formulario.dataset.urlSugerencias;
    const urlEvento = formulario.dataset.urlEvento;

    // Lista de sugerencias, creada con el DOM debajo del buscador
    const lista = document.createElement('ul');
    lista.className = 'sugerencias-buscador';
    lista.id = 'sugerencias-buscador';
    lista.setAttribute('role', 'listbox');
    lista.hidden = true;
    formulario.appendChild(lista);

    // Atributos para lectores de pantalla
    campo.setAttribute('role', 'combobox');
    campo.setAttribute('aria-autocomplete', 'list');
    campo.setAttribute('aria-controls', lista.id);
    campo.setAttribute('aria-expanded', 'false');

    let esperaEscritura = null;  // setTimeout para esperar a que el usuario deje de escribir
    let peticionActual = null;   // AbortController de la búsqueda en curso
    let indiceActivo = -1;       // sugerencia marcada con las flechas

    campo.addEventListener('input', function () {
        clearTimeout(esperaEscritura);
        const texto = campo.value.trim();
        if (texto.length < 2) {
            cerrarSugerencias();
            return;
        }
        // Espera 250 ms sin teclear para no hacer una petición por cada letra
        esperaEscritura = setTimeout(function () {
            buscarSugerencias(texto);
        }, 250);
    });

    function buscarSugerencias(texto) {
        // Si la búsqueda anterior sigue en camino, se cancela (su resultado ya no sirve)
        if (peticionActual) {
            peticionActual.abort();
        }
        peticionActual = new AbortController();

        fetch(urlSugerencias + '?q=' + encodeURIComponent(texto), {
            signal: peticionActual.signal,
            headers: { 'Accept': 'application/json' }
        })
            .then(function (respuesta) {
                return respuesta.ok ? respuesta.json() : [];
            })
            .then(function (sugerencias) {
                mostrarSugerencias(sugerencias, texto);
            })
            .catch(function (error) {
                if (error.name !== 'AbortError') {
                    cerrarSugerencias();
                }
            });
    }

    function mostrarSugerencias(sugerencias, texto) {
        lista.innerHTML = '';
        indiceActivo = -1;
        campo.removeAttribute('aria-activedescendant');

        if (sugerencias.length === 0) {
            const vacio = document.createElement('li');
            vacio.className = 'sugerencia-vacia';
            vacio.textContent = 'No hay próximos eventos con "' + texto + '". Presiona Enter para buscar en todo el catálogo.';
            lista.appendChild(vacio);
        }

        sugerencias.forEach(function (sugerencia, i) {
            const opcion = document.createElement('li');
            opcion.setAttribute('role', 'option');
            opcion.id = 'sugerencia-' + i;

            const enlace = document.createElement('a');
            enlace.href = urlEvento + '?id=' + encodeURIComponent(sugerencia.id);

            // textContent (y no innerHTML) para que el texto del evento nunca se interprete como HTML
            const nombre = document.createElement('strong');
            nombre.textContent = sugerencia.nombre;
            const detalle = document.createElement('span');
            detalle.textContent = sugerencia.fecha + ' · ' + sugerencia.lugar + (sugerencia.disponible ? '' : ' · Agotado');

            enlace.appendChild(nombre);
            enlace.appendChild(detalle);
            opcion.appendChild(enlace);
            lista.appendChild(opcion);
        });

        lista.hidden = false;
        campo.setAttribute('aria-expanded', 'true');
    }

    function cerrarSugerencias() {
        lista.hidden = true;
        lista.innerHTML = '';
        indiceActivo = -1;
        campo.setAttribute('aria-expanded', 'false');
        campo.removeAttribute('aria-activedescendant');
    }

    // Flechas arriba/abajo para moverse, Enter para abrir la sugerencia, Esc para cerrar
    campo.addEventListener('keydown', function (evento) {
        if (lista.hidden) {
            return;
        }
        const opciones = lista.querySelectorAll('[role="option"]');

        if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
            if (opciones.length === 0) {
                return;
            }
            evento.preventDefault();
            let siguiente = indiceActivo + (evento.key === 'ArrowDown' ? 1 : -1);
            if (siguiente < 0) siguiente = opciones.length - 1;
            if (siguiente >= opciones.length) siguiente = 0;
            indiceActivo = siguiente;

            opciones.forEach(function (opcion, i) {
                opcion.classList.toggle('activa', i === indiceActivo);
            });
            campo.setAttribute('aria-activedescendant', opciones[indiceActivo].id);
        } else if (evento.key === 'Enter' && indiceActivo >= 0) {
            evento.preventDefault();
            window.location.href = opciones[indiceActivo].querySelector('a').href;
        } else if (evento.key === 'Escape') {
            cerrarSugerencias();
        }
    });

    // Clic fuera del buscador: se cierran las sugerencias
    document.addEventListener('click', function (evento) {
        if (!formulario.contains(evento.target)) {
            cerrarSugerencias();
        }
    });
}

// =====================================================================
// 3. Confirmaciones antes de enviar
// =====================================================================

// Ej.: <button type="submit" data-confirmar="¿Eliminar este evento?">. Si el usuario cancela, no se envía.
function iniciarConfirmaciones() {
    document.addEventListener('submit', function (evento) {
        const boton = evento.submitter;
        const mensaje = (boton && boton.dataset.confirmar) || evento.target.dataset.confirmar;
        if (mensaje && !window.confirm(mensaje)) {
            evento.preventDefault();
        }
    });
}

// =====================================================================
// 4. Abrir la pregunta de ayuda indicada en la dirección
// =====================================================================

function abrirPreguntaDeLaUrl() {
    if (!window.location.hash) {
        return;
    }
    const destino = document.getElementById(decodeURIComponent(window.location.hash.slice(1)));
    if (destino && destino.tagName === 'DETAILS') {
        destino.open = true;
        destino.scrollIntoView({ block: 'start' });
    }
}
