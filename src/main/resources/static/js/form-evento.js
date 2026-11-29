/*
 * Formulario para crear / editar eventos (formEvento.html). Antes estaba escrito dentro del HTML.
 *
 *  - Pasos 1 a 4 con validación antes de avanzar
 *  - Tipos de boleto de Entrada General (agregar, editar, duplicar, eliminar)
 *  - Zonas del Mapa Numerado (activar, precio y aforo)
 *  - Vista previa en vivo, resumen final y armado de los campos que se envían al servidor
 *
 * Los botones ya no llevan onclick en el HTML: usan data-ir-paso="N" o data-accion="..."
 * y aquí se conectan con addEventListener.
 */
document.addEventListener('DOMContentLoaded', function () {
    const formulario = document.getElementById('formEvento');
    if (!formulario) {
        return;
    }

    let pasoActualGlobal = 1;

    // Muestra un paso sin validar (para abrir directamente un paso al editar)
    function mostrarPaso(numero) {
        document.querySelectorAll('.step-section').forEach(p => p.classList.remove('activo'));
        document.querySelectorAll('.stepper-nav a').forEach(l => l.classList.remove('activo'));
        document.getElementById('paso' + numero).classList.add('activo');
        document.getElementById('nav-paso' + numero).classList.add('activo');
        pasoActualGlobal = numero;
        if (numero === 4) actualizarResumen();
    }

    // Validación y Stepper
    function cambiarPaso(numeroPasoFuturo) {
        if (numeroPasoFuturo > pasoActualGlobal) {
            const seccionActual = document.getElementById('paso' + pasoActualGlobal);
            const camposRequeridos = seccionActual.querySelectorAll('input[required], select[required]');
            let todoLleno = true;

            camposRequeridos.forEach(campo => {
                if (!campo.checkValidity()) {
                    campo.reportValidity();
                    todoLleno = false;
                }
            });

            if (!todoLleno) return;
            document.getElementById('nav-paso' + pasoActualGlobal).classList.add('completado');
        }

        if (numeroPasoFuturo < pasoActualGlobal) {
            for (let i = numeroPasoFuturo; i <= 4; i++) {
                document.getElementById('nav-paso' + i).classList.remove('completado');
            }
        }

        mostrarPaso(numeroPasoFuturo);
        document.querySelector('.main-content').scrollTo({ top: 0, behavior: 'smooth' });
    }

    // Enlaces del stepper y botones "Siguiente" / "Volver" (data-ir-paso="N")
    document.querySelectorAll('[data-ir-paso]').forEach(elemento => {
        elemento.addEventListener('click', evento => {
            evento.preventDefault(); // los enlaces del stepper apuntan a #pasoN; no se salta en la página
            cambiarPaso(parseInt(elemento.dataset.irPaso, 10));
        });
    });

    // Formularios Desplegables
    function toggleFormFase() {
        const form = document.getElementById('formNuevaFase');
        form.hidden = !form.hidden;
    }

    function toggleFormBoleto() {
        const form = document.getElementById('formNuevoBoleto');
        const abrir = form.hidden;
        form.hidden = !abrir;
        // Cancelar una edición: la tarjeta original vuelve a aparecer sin cambios
        if (!abrir && tarjetaEnEdicion) {
            restaurarTarjetaEnEdicion();
        }
        // Al cerrar se limpian las cajas para que el siguiente boleto empiece vacío
        if (!abrir) {
            ['tempTicketName', 'tempTicketPrice', 'tempTicketQty', 'tempTicketDesc'].forEach(id => document.getElementById(id).value = '');
            document.getElementById('tempTicketLimit').value = '4';
        }
    }

    // Agregar Fases Dinámicas
    function agregarFaseVisual() {
        const nombre = document.getElementById('tempNombreFase').value;
        const precio = document.getElementById('tempPrecioFase').value;
        const fecha = document.getElementById('tempFechaFase').value;

        if (!nombre || !precio) { alert("Llenar nombre y precio de fase."); return; }

        const fechaFormat = fecha ? new Date(fecha).toLocaleDateString('es-MX', {month:'short', day:'numeric'}) : 'Sin fecha';

        document.getElementById('listaFasesVisual').insertAdjacentHTML('beforeend', `
            <div class="fase-card">
                <div class="fase-header">
                    <span class="text-dark fw-bold text-xs">${escaparHtml(nombre)}</span>
                    <span class="badge-soft badge-programada">Programada</span>
                </div>
                <div class="fase-body mt-2">
                    <strong>$${escaparHtml(precio)} MXN base</strong>
                    <p class="text-xs text-light-gray mt-1">Hasta ${escaparHtml(fechaFormat)}</p>
                </div>
            </div>
        `);
        toggleFormFase();
    }

    // --- LÓGICA DE BOLETOS DETALLADOS (Entrada General) ---

    // Tarjeta que se está editando: se oculta mientras se edita y se conserva su id
    let tarjetaEnEdicion = null;

    function restaurarTarjetaEnEdicion() {
        tarjetaEnEdicion.hidden = false;
        tarjetaEnEdicion.querySelectorAll('input').forEach(i => i.disabled = false);
        tarjetaEnEdicion = null;
        actualizarProyeccion();
    }

    // Función intermedia que lee el form y manda a renderizar
    function agregarBoletoVisual() {
        const inputNombre = document.getElementById('tempTicketName');
        const inputPrecio = document.getElementById('tempTicketPrice');
        const inputAforo = document.getElementById('tempTicketQty');
        const inputLimite = document.getElementById('tempTicketLimit');
        const inputDesc = document.getElementById('tempTicketDesc');

        // Extraer los valores
        const nombre = inputNombre.value.trim();
        const precioBase = parseFloat(inputPrecio.value) || 0;
        const aforo = parseInt(inputAforo.value) || 0;
        const limite = inputLimite.value || '4';
        const desc = inputDesc.value.trim() || 'Sin descripción';

        // Validación estricta
        if (nombre === '' || precioBase <= 0) {
            alert("Por favor, llena el Nombre del boleto y pon un Precio Base válido.");
            return;
        }

        // Si se está editando un boleto existente se conservan su id y sus ventas
        let id = '', vendidos = 0;
        if (tarjetaEnEdicion) {
            id = tarjetaEnEdicion.dataset.id || '';
            vendidos = parseInt(tarjetaEnEdicion.dataset.vendidos, 10) || 0;
            if (aforo < vendidos) {
                alert('El aforo no puede ser menor a los ' + vendidos + ' boletos que ya se vendieron.');
                return;
            }
            if (vendidos > 0 && normalizar(nombre) !== normalizar(tarjetaEnEdicion.dataset.nombre)) {
                alert('No puedes cambiar el nombre de este boleto porque ya tiene ventas.');
                return;
            }
            const anterior = tarjetaEnEdicion;
            tarjetaEnEdicion = null;
            renderizarBoleto(nombre, precioBase, aforo, limite, desc, id, vendidos, anterior);
            anterior.remove();
        } else {
            renderizarBoleto(nombre, precioBase, aforo, limite, desc);
        }

        // Ocultamos el formulario
        document.getElementById('formNuevoBoleto').hidden = true;

        // Limpiamos las cajas de texto para el siguiente boleto
        inputNombre.value = '';
        inputPrecio.value = '';
        inputAforo.value = '';
        inputDesc.value = '';
    }

    function escaparHtml(texto) {
        return String(texto).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    // Función principal de renderizado HTML
    function renderizarBoleto(nombre, precioBase, aforo, limite, desc, id = '', vendidos = 0, antesDe = null) {
        const comision = precioBase * 0.12;
        const precioAsistente = precioBase + comision;

        // Estilos dinámicos (clases en formEvento.css)
        const isVIP = precioBase >= 1000;
        const cardClass = isVIP ? 'ticket-card-detailed alta-demanda' : 'ticket-card-detailed';
        const badgeHTML = isVIP ? `<div class="alta-demanda-badge">ALTA DEMANDA SUGERIDA</div>` : '';
        const iconHTML = isVIP ? `<i class="fas fa-star"></i>` : `#`;
        const ventasHTML = vendidos > 0
            ? `<span class="badge-soft badge-vendidos">${vendidos.toLocaleString('en-US')} vendidos</span>`
            : '';

        const html = `
            <div class="${cardClass}" data-id="${escaparHtml(id)}" data-vendidos="${vendidos}" data-nombre="${escaparHtml(nombre)}"
                 data-precio="${precioBase}" data-aforo="${aforo}" data-limite="${escaparHtml(limite)}" data-desc="${escaparHtml(desc)}">
                <!-- Campos reales que se envían al backend al publicar el evento (Paso 4) -->
                <input type="hidden" name="tipoId" value="${escaparHtml(id)}">
                <input type="hidden" name="tipoNombre" value="${escaparHtml(nombre)}">
                <input type="hidden" name="tipoPrecio" value="${precioBase}">
                <input type="hidden" name="tipoAforo" value="${aforo}">
                <input type="hidden" name="tipoDescripcion" value="${escaparHtml(desc)}">
                ${badgeHTML}
                <div class="ticket-header">
                    <div class="ticket-title-area">
                        <div class="ticket-icon">${iconHTML}</div>
                        <div>
                            <strong class="ticket-nombre">${escaparHtml(nombre)}</strong> <span class="badge-soft badge-activo">Activo</span> ${ventasHTML}
                            <p class="ticket-descripcion">${escaparHtml(desc)}</p>
                        </div>
                    </div>
                    <div class="ticket-price-area">
                        <span class="ticket-precio-etiqueta">PRECIO AL ASISTENTE</span>
                        <div class="ticket-precio${isVIP ? ' ticket-precio-vip' : ''}">$${precioAsistente.toLocaleString('en-US', {minimumFractionDigits: 0})} <small class="ticket-precio-moneda">MXN</small></div>
                    </div>
                </div>

                <div class="ticket-stats-grid">
                    <div class="stat-col"><span>Precio Base Promotor</span><strong>$${precioBase.toLocaleString('en-US')} MXN</strong></div>
                    <div class="stat-col"><span>Comisión Konticket (12%)</span><strong>+$${comision.toLocaleString('en-US')} MXN</strong></div>
                    <div class="stat-col"><span>Aforo Asignado</span><strong>${aforo.toLocaleString('en-US')} boletos</strong></div>
                    <div class="stat-col"><span>Límite por Compra</span><strong>${escaparHtml(limite)} boletos / persona</strong></div>
                </div>

                <div class="ticket-footer">
                    <div><i class="fas ${isVIP ? 'fa-shield-alt text-pink' : 'fa-lock'}"></i> <span class="${isVIP ? 'texto-vip' : ''}">${isVIP ? 'Incluye control antifraude reforzado por QR dinámico' : 'Venta habilitada inmediatamente tras publicación'}</span></div>
                    <div class="ticket-actions">
                        <i class="fas fa-pen" title="Editar" data-accion="editar-boleto"></i>
                        <i class="fas fa-copy" title="Duplicar" data-accion="copiar-boleto"></i>
                        <i class="fas fa-trash${vendidos > 0 ? ' accion-deshabilitada' : ''}" title="${vendidos > 0 ? 'No se puede eliminar: ya tiene ventas' : 'Eliminar'}" data-accion="eliminar-boleto"></i>
                    </div>
                </div>
            </div>
        `;

        if (antesDe) {
            antesDe.insertAdjacentHTML('beforebegin', html);
        } else {
            document.getElementById('listaBoletosVisual').insertAdjacentHTML('beforeend', html);
        }
        actualizarProyeccion();
    }

    // Acciones de las tarjetas
    function eliminarBoleto(elemento) {
        const tarjeta = elemento.closest('.ticket-card-detailed');
        const vendidos = parseInt(tarjeta.dataset.vendidos, 10) || 0;
        if (vendidos > 0) {
            alert('Este boleto ya tiene ' + vendidos + ' ventas, no se puede eliminar. Puedes cambiar su precio o aforo.');
            return;
        }
        if (confirm("¿Estás seguro de eliminar este tipo de boleto?")) {
            tarjeta.remove();
            actualizarProyeccion();
        }
    }

    function copiarBoleto(elemento) {
        const d = elemento.closest('.ticket-card-detailed').dataset;
        renderizarBoleto(d.nombre + ' (Copia)', parseFloat(d.precio) || 0, parseInt(d.aforo, 10) || 0, d.limite, d.desc);
    }

    function editarBoleto(elemento) {
        if (tarjetaEnEdicion) restaurarTarjetaEnEdicion();
        const tarjeta = elemento.closest('.ticket-card-detailed');
        const d = tarjeta.dataset;
        document.getElementById('tempTicketName').value = d.nombre;
        document.getElementById('tempTicketPrice').value = d.precio;
        document.getElementById('tempTicketQty').value = d.aforo;
        document.getElementById('tempTicketLimit').value = d.limite;
        document.getElementById('tempTicketDesc').value = d.desc === 'Sin descripción' ? '' : d.desc;

        // La tarjeta se oculta (y no se envía) mientras se edita; "Cancelar" la restaura
        tarjetaEnEdicion = tarjeta;
        tarjeta.hidden = true;
        tarjeta.querySelectorAll('input').forEach(i => i.disabled = true);
        actualizarProyeccion();

        const formBoleto = document.getElementById('formNuevoBoleto');
        formBoleto.hidden = false;
        formBoleto.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }

    // Un solo listener para todos los botones con data-accion (también los de tarjetas creadas después)
    const acciones = {
        'alternar-form-fase': toggleFormFase,
        'agregar-fase': agregarFaseVisual,
        'alternar-form-boleto': toggleFormBoleto,
        'agregar-boleto': agregarBoletoVisual,
        'editar-boleto': editarBoleto,
        'copiar-boleto': copiarBoleto,
        'eliminar-boleto': eliminarBoleto
    };
    formulario.addEventListener('click', evento => {
        const elemento = evento.target.closest('[data-accion]');
        if (elemento && acciones[elemento.dataset.accion]) {
            acciones[elemento.dataset.accion](elemento);
        }
    });

    // --- ZONAS DEL MAPA (Mapa Numerado) ---
    function normalizar(texto) {
        return String(texto || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/[^a-z0-9]/g, '');
    }

    function filasZona() {
        return Array.from(document.querySelectorAll('.fila-zona'));
    }

    function aforoDeZona(fila) {
        if (fila.dataset.numerada === 'true') return parseInt(fila.dataset.asientos, 10) || 0;
        return parseInt(fila.querySelector('.zona-aforo').value, 10) || 0;
    }

    // Tipos de boleto que se van a guardar según la modalidad elegida
    function tiposActivos() {
        if (campoModalidad.value === 'NUMERADO') {
            return filasZona().filter(f => f.querySelector('.zona-vender').checked).map(f => ({
                id: f.dataset.tipoId || '',
                nombre: f.dataset.nombre,
                precio: parseFloat(f.querySelector('.zona-precio').value) || 0,
                aforo: aforoDeZona(f),
                descripcion: f.querySelector('.zona-desc').value.trim(),
                vendidos: parseInt(f.dataset.vendidos, 10) || 0
            }));
        }
        return Array.from(document.querySelectorAll('#listaBoletosVisual .ticket-card-detailed'))
            .filter(t => !t.hidden)
            .map(t => ({
                id: t.dataset.id || '',
                nombre: t.dataset.nombre,
                precio: parseFloat(t.dataset.precio) || 0,
                aforo: parseInt(t.dataset.aforo, 10) || 0,
                descripcion: t.dataset.desc,
                vendidos: parseInt(t.dataset.vendidos, 10) || 0
            }));
    }

    function actualizarProyeccion() {
        const tipos = tiposActivos();
        const aforo = tipos.reduce((s, t) => s + t.aforo, 0);
        const total = tipos.reduce((s, t) => s + t.precio * t.aforo, 0);
        const textoTotal = '$' + total.toLocaleString('en-US') + ' MXN';
        document.getElementById('totalProyeccion').textContent = textoTotal;
        document.getElementById('totalAforo').textContent = aforo.toLocaleString('en-US');
        document.getElementById('aforoMapa').textContent = aforo.toLocaleString('en-US');
        document.getElementById('proyeccionMapa').textContent = textoTotal;
    }

    // --- VISTA PREVIA EN VIVO (PASO 1) ---
    const campoNombre = document.getElementById('nombre');
    const campoDescripcion = document.getElementById('descripcion');
    const campoCategoria = document.getElementById('categoria');
    const campoFecha = document.getElementById('fechaHoraEvento');
    const campoLugar = document.getElementById('lugar');
    const campoCapacidad = document.getElementById('capacidad');
    const campoEstado = document.getElementById('estadoEvento');
    const campoImagen = document.getElementById('imagenFile');
    const campoCroquis = document.getElementById('croquisFile');
    const campoModalidad = document.getElementById('modalidadAsientos');
    const imagenActual = document.getElementById('imagenActual');
    let urlImagenPrevia = null;

    function formatearFecha(valor) {
        if (!valor) return '';
        const fecha = new Date(valor);
        if (isNaN(fecha)) return '';
        return fecha.toLocaleDateString('es-MX', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' })
            + ' • ' + fecha.toLocaleTimeString('es-MX', { hour: '2-digit', minute: '2-digit' });
    }

    function actualizarVistaPrevia() {
        const nombre = campoNombre.value.trim();
        const descripcion = campoDescripcion.value.trim();
        document.getElementById('previewNombre').textContent = nombre || '[Nombre de tu Evento]';
        document.getElementById('previewDescripcion').textContent = descripcion;
        document.getElementById('previewCategoria').textContent = campoCategoria.value || '[Categoría]';

        const detalle = [formatearFecha(campoFecha.value), campoLugar.value.trim()].filter(Boolean).join(' · ');
        document.getElementById('previewDetalle').textContent = detalle;
    }

    // Al editar, la vista previa arranca con el banner guardado
    if (imagenActual) {
        document.getElementById('previewImagen').style.backgroundImage = 'url(' + imagenActual.dataset.url + ')';
    }

    campoImagen.addEventListener('change', () => {
        const archivo = campoImagen.files[0];
        const caja = document.getElementById('previewImagen');
        if (urlImagenPrevia) URL.revokeObjectURL(urlImagenPrevia);
        if (archivo) {
            urlImagenPrevia = URL.createObjectURL(archivo);
            caja.style.backgroundImage = 'url(' + urlImagenPrevia + ')';
            document.getElementById('nombreImagen').textContent = archivo.name;
        } else {
            urlImagenPrevia = null;
            caja.style.backgroundImage = imagenActual ? 'url(' + imagenActual.dataset.url + ')' : '';
            document.getElementById('nombreImagen').textContent = imagenActual ? 'Deja vacío para conservar el banner actual' : '';
        }
    });

    campoCroquis.addEventListener('change', () => {
        document.getElementById('nombreCroquis').textContent = campoCroquis.files[0] ? campoCroquis.files[0].name : '';
    });

    [campoNombre, campoDescripcion, campoCategoria, campoFecha, campoLugar].forEach(campo => {
        campo.addEventListener('input', actualizarVistaPrevia);
        campo.addEventListener('change', actualizarVistaPrevia);
    });
    actualizarVistaPrevia();

    // Activar/desactivar zonas recalcula aforo y proyección
    filasZona().forEach(fila => {
        const casilla = fila.querySelector('.zona-vender');
        const actualizarFila = () => {
            fila.classList.toggle('activa', casilla.checked);
            fila.querySelectorAll('.zona-precio, .zona-desc, .zona-aforo').forEach(i => i.disabled = !casilla.checked);
            actualizarProyeccion();
        };
        casilla.addEventListener('change', actualizarFila);
        fila.querySelectorAll('input:not(.zona-vender)').forEach(i => i.addEventListener('input', actualizarProyeccion));
        actualizarFila();
    });

    // --- MODALIDAD DE ASIGNACIÓN DE ESPACIOS (PASO 3) ---
    const modalidadOriginal = campoModalidad.value === 'NUMERADO' ? 'NUMERADO' : 'GENERAL';
    const modalidadBloqueada = campoModalidad.dataset.bloqueada === 'true';

    function seleccionarModalidad(modalidad) {
        if (modalidadBloqueada && modalidad !== modalidadOriginal) {
            alert('No puedes cambiar la modalidad: este evento ya tiene boletos vendidos.');
            return;
        }
        campoModalidad.value = modalidad;
        document.querySelectorAll('#selectorModalidad button').forEach(boton => {
            boton.classList.toggle('active', boton.dataset.modalidad === modalidad);
        });
        const numerado = modalidad === 'NUMERADO';
        document.getElementById('avisoModalidad').hidden = !numerado;
        document.getElementById('panelMapa').hidden = !numerado;
        document.getElementById('seccionTiposGenerales').hidden = numerado;
        actualizarProyeccion();
    }

    document.querySelectorAll('#selectorModalidad button[data-modalidad]').forEach(boton => {
        boton.addEventListener('click', () => seleccionarModalidad(boton.dataset.modalidad));
    });

    // --- BOLETOS QUE YA EXISTEN (al editar) ---
    document.querySelectorAll('.tipo-existente').forEach(el => {
        const d = el.dataset;
        const precio = parseFloat(d.precio) || 0;
        const aforo = parseInt(d.aforo, 10) || 0;
        const vendidos = parseInt(d.vendidos, 10) || 0;
        const fila = modalidadOriginal === 'NUMERADO'
            ? filasZona().find(f => normalizar(f.dataset.nombre) === normalizar(d.nombre) || normalizar(f.dataset.codigo) === normalizar(d.nombre))
            : null;
        if (fila) {
            fila.dataset.tipoId = d.id;
            fila.dataset.vendidos = vendidos;
            const casilla = fila.querySelector('.zona-vender');
            casilla.checked = true;
            casilla.dispatchEvent(new Event('change'));
            fila.querySelector('.zona-precio').value = precio;
            fila.querySelector('.zona-desc').value = d.descripcion || '';
            const campoAforo = fila.querySelector('.zona-aforo');
            if (campoAforo) campoAforo.value = aforo;
            if (vendidos > 0) {
                casilla.disabled = true; // con ventas no se puede dejar de vender
                fila.querySelector('.zona-vendidos').textContent = vendidos + ' vendidos';
            }
        } else {
            renderizarBoleto(d.nombre, precio, aforo, '4', d.descripcion || 'Sin descripción', d.id, vendidos);
        }
    });

    seleccionarModalidad(modalidadOriginal);

    // --- ENVÍO: los tipos de boleto salen de la tabla de zonas o de las tarjetas ---
    formulario.addEventListener('submit', e => {
        const numerado = campoModalidad.value === 'NUMERADO';
        const contenedor = document.getElementById('camposZonas');
        contenedor.innerHTML = '';

        // Las tarjetas de Entrada General solo se envían en esa modalidad
        document.querySelectorAll('#listaBoletosVisual .ticket-card-detailed').forEach(t => {
            t.querySelectorAll('input').forEach(i => i.disabled = numerado || t.hidden);
        });

        const tipos = tiposActivos();
        const problemas = [];
        if (!tipos.length) problemas.push(numerado ? 'Activa al menos una zona del mapa.' : 'Agrega al menos un tipo de boleto.');
        tipos.forEach(t => {
            if (t.precio <= 0) problemas.push('Pon un precio a «' + t.nombre + '».');
            if (t.aforo <= 0) problemas.push('Indica cuántos lugares tiene «' + t.nombre + '».');
            if (t.aforo < t.vendidos) problemas.push('«' + t.nombre + '» ya vendió ' + t.vendidos + ' boletos; su aforo no puede ser menor.');
        });
        if (problemas.length) {
            e.preventDefault();
            alert(problemas.join('\n'));
            if (pasoActualGlobal !== 3) mostrarPaso(3);
            return;
        }

        if (numerado) {
            tipos.forEach(t => {
                const campos = [
                    { nombre: 'tipoId', valor: t.id },
                    { nombre: 'tipoNombre', valor: t.nombre },
                    { nombre: 'tipoPrecio', valor: t.precio },
                    { nombre: 'tipoAforo', valor: t.aforo },
                    { nombre: 'tipoDescripcion', valor: t.descripcion }
                ];

                campos.forEach(campoDatos => {
                    const campo = document.createElement('input');
                    campo.type = 'hidden';
                    campo.name = campoDatos.nombre;
                    campo.value = campoDatos.valor;
                    contenedor.appendChild(campo);
                });
            });
        }
    });

    // --- RESUMEN FINAL (PASO 4) ---
    function filaResumen(etiqueta, valor) {
        const fila = document.createElement('div');
        fila.className = 'resumen-fila';
        const e = document.createElement('span');
        e.textContent = etiqueta;
        const v = document.createElement('strong');
        v.textContent = valor;
        fila.append(e, v);
        return fila;
    }

    function actualizarResumen() {
        const contenedor = document.getElementById('resumenFinal');
        const avisos = document.getElementById('resumenAvisos');
        contenedor.innerHTML = '';
        avisos.innerHTML = '';

        const tipos = tiposActivos();
        const aforoTotal = tipos.reduce((s, t) => s + t.aforo, 0);
        const proyeccion = tipos.reduce((s, t) => s + t.precio * t.aforo, 0);
        const capacidad = parseInt(campoCapacidad.value, 10) || 0;
        const estadoTexto = campoEstado.options[campoEstado.selectedIndex].text;
        const banner = campoImagen.files[0] ? campoImagen.files[0].name : (imagenActual ? 'Banner actual' : 'Sin imagen');

        contenedor.append(
            filaResumen('Evento', campoNombre.value.trim() || '—'),
            filaResumen('Categoría', campoCategoria.value || '—'),
            filaResumen('Fecha', formatearFecha(campoFecha.value) || '—'),
            filaResumen('Lugar', campoLugar.value.trim() || '—'),
            filaResumen('Capacidad', capacidad ? capacidad.toLocaleString('es-MX') : '—'),
            filaResumen('Modalidad', campoModalidad.value === 'NUMERADO' ? 'Mapa Numerado' : 'Entrada General'),
            filaResumen('Banner', banner),
            filaResumen(campoModalidad.value === 'NUMERADO' ? 'Zonas a la venta' : 'Tipos de boleto', String(tipos.length)),
            filaResumen('Aforo asignado', aforoTotal.toLocaleString('es-MX') + (capacidad ? ' de ' + capacidad.toLocaleString('es-MX') : '')),
            filaResumen('Proyección de ingresos', '$' + proyeccion.toLocaleString('es-MX') + ' MXN'),
            filaResumen('Estado', estadoTexto)
        );

        if (tipos.length) {
            const lista = document.createElement('ul');
            lista.className = 'resumen-boletos';
            tipos.forEach(t => {
                const item = document.createElement('li');
                item.textContent = t.nombre + ' — $' + t.precio.toLocaleString('es-MX') + ' MXN × ' + t.aforo.toLocaleString('es-MX');
                lista.appendChild(item);
            });
            contenedor.appendChild(lista);
        }

        const faltantes = [];
        if (!campoNombre.value.trim()) faltantes.push('Falta el nombre del evento (Paso 1).');
        if (!campoFecha.value) faltantes.push('Falta la fecha y hora (Paso 2).');
        if (!campoLugar.value.trim()) faltantes.push('Falta el lugar del evento (Paso 2).');
        if (!capacidad) faltantes.push('Falta la capacidad del recinto (Paso 2); se usará el aforo de los boletos.');
        if (!tipos.length) faltantes.push(campoModalidad.value === 'NUMERADO' ? 'No has activado zonas del mapa (Paso 3).' : 'No has agregado tipos de boleto (Paso 3).');
        if (capacidad && aforoTotal > capacidad) faltantes.push('El aforo de los boletos supera la capacidad del recinto.');

        faltantes.forEach(texto => {
            const aviso = document.createElement('p');
            aviso.className = 'resumen-aviso';
            aviso.textContent = '⚠ ' + texto;
            avisos.appendChild(aviso);
        });
    }

    // Al editar desde el panel se puede abrir directo en un paso (ej. ?paso=3)
    const pasoInicial = parseInt(formulario.dataset.pasoInicial, 10) || 1;
    if (pasoInicial > 1) mostrarPaso(pasoInicial);
});
