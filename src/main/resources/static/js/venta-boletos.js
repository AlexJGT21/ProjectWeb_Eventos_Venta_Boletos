/*
 * Venta de boletos (ventaBoletos.html): mapa de zonas, selección de asientos y resumen de la compra.
 * Antes estaba dentro del HTML. Lee los datos que manda el servidor desde #datosZonas (atributos data-*).
 * El servidor vuelve a calcular precios y disponibilidad al continuar; esto solo es la vista previa.
 */
(function () {
    // Mismas tasas que CompraService (el servidor recalcula todo al continuar)
    const TASA_SERVICIO = 0.12;
    const TASA_IVA = 0.16;

    const datos = document.getElementById('datosZonas');
    const eventoId = datos.dataset.evento;
    const maximo = parseInt(datos.dataset.maximo, 10) || 8;
    const lugar = datos.dataset.lugar || '';

    // Lee las zonas que mandó el servidor
    const zonas = {};
    datos.querySelectorAll('.dato-zona').forEach(el => {
        const d = el.dataset;
        zonas[d.codigo] = {
            codigo: d.codigo,
            nombre: d.nombre,
            descripcion: d.descripcion || '',
            color: d.color,
            iniciales: d.iniciales,
            tipoId: d.tipo || '',
            precio: parseFloat(d.precio) || 0,
            disponibles: parseInt(d.disponibles, 10) || 0,
            enVenta: d.enVenta === 'true',
            numerada: d.numerada === 'true',
            filas: d.filas ? d.filas.split(',') : [],
            porFila: parseInt(d.porFila, 10) || 0,
            pasillos: d.pasillos ? d.pasillos.split(',').map(Number) : [],
            ocupados: new Set(d.ocupados ? d.ocupados.split(',') : []),
            total: parseInt(d.total, 10) || 0
        };
    });

    let zonaActual = null;
    let seleccion = [];   // asientos elegidos, ej. ["D8", "E8"]
    let cantidad = 0;     // para zonas sin asientos

    const fmt = n => '$' + n.toLocaleString('es-MX', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' MXN';
    const fmtPrecio = n => '$' + n.toLocaleString('es-MX', { maximumFractionDigits: 2 }) + ' MXN';
    const redondear = n => Math.round(n * 100) / 100;
    const limite = () => zonaActual ? Math.min(maximo, zonaActual.disponibles) : 0;

    function ordenarAsientos(lista) {
        return lista.slice().sort((a, b) => a[0] === b[0] ? parseInt(a.slice(1)) - parseInt(b.slice(1)) : a.localeCompare(b));
    }

    // ---------- Zona ----------
    function seleccionarZona(codigo, asientosIniciales) {
        const zona = zonas[codigo];
        if (!zona || !zona.enVenta) return;
        zonaActual = zona;
        seleccion = [];
        cantidad = zona.numerada ? 0 : 1;

        if (asientosIniciales && zona.numerada) {
            asientosIniciales.forEach(a => {
                const fila = a[0], num = parseInt(a.slice(1), 10);
                if (zona.filas.includes(fila) && num >= 1 && num <= zona.porFila
                    && !zona.ocupados.has(a) && seleccion.length < limite()) {
                    seleccion.push(a);
                }
            });
        }

        document.getElementById('barraZona').style.display = 'flex';
        document.getElementById('zonaPlaceholder').style.display = 'none';
        document.getElementById('zonaIniciales').textContent = zona.iniciales;
        document.getElementById('zonaIniciales').style.backgroundColor = zona.color;
        document.getElementById('zonaTitulo').textContent = zona.nombre + ' – ' + zona.descripcion;
        document.getElementById('zonaFilas').textContent = zona.numerada
            ? 'Fila ' + zona.filas[0] + ' a Fila ' + zona.filas[zona.filas.length - 1] + ' · ' + zona.total + ' asientos'
            : 'Sin asiento asignado';
        document.getElementById('zonaDisponibles').textContent = zona.disponibles.toLocaleString('es-MX') + ' disponibles';
        document.getElementById('zonaPrecio').textContent = fmtPrecio(zona.precio);
        document.getElementById('leyendaAsientos').style.display = zona.numerada ? 'flex' : 'none';
        document.getElementById('display-visibilidad').textContent = 'Visibilidad: ' + zona.descripcion;

        // Estado visual del mapa, pastillas y tarjetas
        document.querySelectorAll('.zona-mapa').forEach(g => {
            g.classList.toggle('seleccionada', g.dataset.zona === codigo);
            g.classList.toggle('atenuada', g.dataset.zona !== codigo && !g.classList.contains('no-disponible'));
        });
        document.querySelectorAll('.filter-btn').forEach(b => b.classList.toggle('active', b.dataset.zona === codigo));
        document.querySelectorAll('.zona-opcion').forEach(c => c.classList.toggle('active', c.dataset.zona === codigo));

        dibujarAsientos();
        actualizarResumen();
    }

    // ---------- Asientos ----------
    function dibujarAsientos() {
        const contenedor = document.getElementById('matrizAsientos');
        contenedor.innerHTML = '';
        if (!zonaActual || !zonaActual.numerada) return;

        zonaActual.filas.forEach(fila => {
            const filaEl = document.createElement('div');
            filaEl.className = 'seat-row';
            const tieneSeleccion = seleccion.some(a => a[0] === fila);

            const etiqueta = () => {
                const s = document.createElement('span');
                s.className = 'row-label' + (tieneSeleccion ? ' row-label-pink' : '');
                s.textContent = fila;
                return s;
            };
            filaEl.appendChild(etiqueta());

            let grupo = document.createElement('div');
            grupo.className = 'seat-group';
            for (let n = 1; n <= zonaActual.porFila; n++) {
                const codigo = fila + n;
                const asiento = document.createElement('span');
                asiento.className = 'seat ' + (zonaActual.ocupados.has(codigo) ? 'occupied'
                    : (seleccion.includes(codigo) ? 'selected' : 'available'));
                asiento.textContent = n;
                asiento.dataset.asiento = codigo;
                asiento.title = 'Fila ' + fila + ' · Asiento ' + n;
                grupo.appendChild(asiento);
                if (zonaActual.pasillos.includes(n) && n < zonaActual.porFila) {
                    filaEl.appendChild(grupo);
                    grupo = document.createElement('div');
                    grupo.className = 'seat-group';
                }
            }
            filaEl.appendChild(grupo);
            filaEl.appendChild(etiqueta());
            contenedor.appendChild(filaEl);
        });
    }

    document.getElementById('matrizAsientos').addEventListener('click', e => {
        const asiento = e.target.closest('.seat');
        if (!asiento || asiento.classList.contains('occupied')) return;
        const codigo = asiento.dataset.asiento;
        if (seleccion.includes(codigo)) {
            seleccion = seleccion.filter(a => a !== codigo);
        } else if (seleccion.length < limite()) {
            seleccion.push(codigo);
        } else {
            avisarLimite();
            return;
        }
        dibujarAsientos();
        actualizarResumen();
    });

    // Resalta la indicación de la leyenda en lugar de abrir una alerta
    let temporizadorAviso = null;
    function avisarLimite() {
        const hint = document.querySelector('.legend-hint');
        if (!hint) return;
        if (!hint.dataset.original) hint.dataset.original = hint.textContent;
        hint.textContent = '⚠️ Llegaste al máximo de ' + limite() + ' asientos en esta compra';
        hint.classList.add('aviso-limite');
        clearTimeout(temporizadorAviso);
        temporizadorAviso = setTimeout(() => {
            hint.textContent = hint.dataset.original;
            hint.classList.remove('aviso-limite');
        }, 2500);
    }

    // ---------- Resumen y formulario ----------
    function actualizarResumen() {
        const numerada = zonaActual && zonaActual.numerada;
        const n = zonaActual ? (numerada ? seleccion.length : cantidad) : 0;
        const precio = zonaActual ? zonaActual.precio : 0;
        const subtotal = redondear(precio * n);
        const cargos = redondear(subtotal * TASA_SERVICIO);
        const iva = redondear((subtotal + cargos) * TASA_IVA);
        const ordenados = ordenarAsientos(seleccion);

        // Etiquetas de asientos con botón para quitar
        const etiquetas = document.getElementById('etiquetasAsientos');
        etiquetas.querySelectorAll('.quitar-asiento').forEach(t => t.remove());
        document.getElementById('etiquetaResumen').textContent = numerada || !zonaActual ? 'Asientos seleccionados:' : 'Boletos seleccionados:';
        document.getElementById('contadorBoletos').textContent = n + (n === 1 ? ' boleto' : ' boletos');
        ordenados.forEach(a => {
            const t = document.createElement('button');
            t.type = 'button';
            t.className = 'tag-outline quitar-asiento';
            t.textContent = 'Fila ' + a[0] + ' – Asiento ' + a.slice(1) + ' ✕';
            t.addEventListener('click', () => {
                seleccion = seleccion.filter(s => s !== a);
                dibujarAsientos();
                actualizarResumen();
            });
            etiquetas.appendChild(t);
        });

        document.getElementById('display-ubicacion').textContent = zonaActual ? lugar + ' • ' + zonaActual.nombre : lugar;
        document.getElementById('display-fila').textContent = numerada && n
            ? 'Fila' + (new Set(ordenados.map(a => a[0])).size > 1 ? 's ' : ' ') + [...new Set(ordenados.map(a => a[0]))].join(', ')
            : (zonaActual && !numerada ? 'Admisión general' : '—');
        document.getElementById('display-asientos').textContent = numerada && n ? 'Asientos ' + ordenados.join(', ')
            : (zonaActual && !numerada ? 'Sin asiento asignado' : '—');

        document.getElementById('display-cantidad').textContent = n;
        document.getElementById('display-qty-sub').textContent = n;
        document.getElementById('btn-qty-text').textContent = n;
        document.getElementById('display-precio').textContent = fmtPrecio(precio);
        document.getElementById('display-subtotal').textContent = fmt(subtotal);
        document.getElementById('display-cargos').textContent = fmt(cargos);
        document.getElementById('display-iva').textContent = fmt(iva);
        document.getElementById('display-total').textContent = fmt(redondear(subtotal + cargos + iva));

        // En zonas con asientos la cantidad la marca el mapa
        document.getElementById('btn-qty-minus').disabled = !zonaActual || numerada || cantidad <= 1;
        document.getElementById('btn-qty-plus').disabled = !zonaActual || numerada || cantidad >= limite();

        document.getElementById('input-tipo-id').value = zonaActual ? zonaActual.tipoId : '';
        document.getElementById('input-asientos').value = numerada ? ordenados.join(',') : '';
        document.getElementById('input-cantidad').value = n;
        document.getElementById('btn-continuar').disabled = n === 0;

        // La URL conserva la selección (se puede recargar o compartir)
        if (zonaActual) {
            let url = '?id=' + eventoId + '&zona=' + zonaActual.codigo;
            if (numerada && n) url += '&asientos=' + ordenados.join(',');
            history.replaceState(null, '', url + '#seleccion');
        }
    }

    document.getElementById('btn-qty-minus').addEventListener('click', () => {
        if (cantidad > 1) { cantidad--; actualizarResumen(); }
    });
    document.getElementById('btn-qty-plus').addEventListener('click', () => {
        if (cantidad < limite()) { cantidad++; actualizarResumen(); }
    });

    // ---------- Mapa: estado inicial, clics y tooltip ----------
    const tooltip = document.getElementById('tooltipZona');
    document.querySelectorAll('.zona-mapa').forEach(g => {
        const zona = zonas[g.dataset.zona];
        if (!zona || !zona.enVenta) g.classList.add('no-disponible');
        g.addEventListener('click', () => seleccionarZona(g.dataset.zona));
        if (tooltip) {
            g.addEventListener('mousemove', e => {
                const caja = tooltip.parentElement.getBoundingClientRect();
                tooltip.textContent = zona
                    ? zona.nombre + (zona.enVenta ? ' · ' + fmtPrecio(zona.precio) : ' · No disponible')
                    : 'No disponible';
                tooltip.style.left = (e.clientX - caja.left) + 'px';
                tooltip.style.top = (e.clientY - caja.top) + 'px';
                tooltip.style.display = 'block';
            });
            g.addEventListener('mouseleave', () => tooltip.style.display = 'none');
        }
    });
    document.querySelectorAll('.filter-btn, .zona-opcion').forEach(el => {
        el.addEventListener('click', () => seleccionarZona(el.dataset.zona));
    });

    // Restaura la selección de la URL (?zona=...&asientos=...)
    const zonaInicial = datos.dataset.zonaInicial;
    const asientosIniciales = datos.dataset.asientosIniciales;
    if (zonaInicial && zonas[zonaInicial]) {
        seleccionarZona(zonaInicial, asientosIniciales ? asientosIniciales.toUpperCase().split(',') : null);
    } else {
        // Sin mapa: preselecciona el primer tipo de boleto a la venta
        const primera = Object.values(zonas).find(z => z.enVenta && !z.numerada && !document.querySelector('.zona-mapa'));
        if (primera) seleccionarZona(primera.codigo);
        else actualizarResumen();
    }
})();
