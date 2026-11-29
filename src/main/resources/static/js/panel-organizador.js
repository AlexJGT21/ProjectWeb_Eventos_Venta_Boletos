/*
 * Panel del organizador (panelOrganizador.html)
 *
 *  1. Los filtros de evento y periodo se aplican en cuanto se cambia la opción, sin botón "Filtrar".
 *     Funciona con cualquier <select data-autoenviar> que esté dentro de un formulario.
 *  2. Tooltip de la gráfica "Ritmo de Venta": al pasar el mouse muestra la fecha y los boletos de ese día.
 *
 * (La confirmación antes de eliminar un evento está en comun.js, con data-confirmar.)
 */
document.addEventListener('DOMContentLoaded', function () {
    iniciarFiltrosAutomaticos();
    iniciarTooltipGrafica();
});

// =====================================================================
// 1. Filtros automáticos
// =====================================================================

function iniciarFiltrosAutomaticos() {
    document.querySelectorAll('select[data-autoenviar]').forEach(function (selector) {
        selector.addEventListener('change', function () {
            if (selector.form) {
                selector.form.submit();
            }
        });
    });
}

// =====================================================================
// 2. Tooltip de la gráfica
// =====================================================================

function iniciarTooltipGrafica() {
    const contenedor = document.querySelector('.line-chart-wrapper[data-ventas]');
    if (!contenedor || !contenedor.dataset.ventas) {
        return;
    }
    const grafica = contenedor.querySelector('svg');
    const ventas = contenedor.dataset.ventas.split(',').map(Number);
    const fechas = (contenedor.dataset.fechas || '').split(',');
    const maximo = parseInt(contenedor.dataset.maximo, 10) || 0;
    if (!grafica || ventas.length === 0) {
        return;
    }

    // Línea guía, punto y globo: se crean con el DOM dentro del contenedor de la gráfica
    const guia = crearElemento('grafica-guia');
    const punto = crearElemento('grafica-punto');
    const globo = crearElemento('grafica-tooltip');

    function crearElemento(clase) {
        const elemento = document.createElement('div');
        elemento.className = clase;
        contenedor.appendChild(elemento);
        return elemento;
    }

    function mostrar(visible) {
        const valor = visible ? 'block' : 'none';
        guia.style.display = valor;
        punto.style.display = valor;
        globo.style.display = valor;
    }

    contenedor.addEventListener('mousemove', function (evento) {
        const cajaContenedor = contenedor.getBoundingClientRect();
        const cajaGrafica = grafica.getBoundingClientRect();

        // Día más cercano a la posición del mouse
        const proporcion = Math.min(1, Math.max(0, (evento.clientX - cajaGrafica.left) / cajaGrafica.width));
        const indice = ventas.length > 1 ? Math.round(proporcion * (ventas.length - 1)) : 0;

        // Mismas cuentas que OrganizadorService.curvaVentas (viewBox de 800 x 250, línea entre y=230 y y=20)
        const xRelativa = ventas.length > 1 ? indice / (ventas.length - 1) : 0;
        const yViewBox = 230 - (maximo > 0 ? ventas[indice] * 210 / maximo : 0);

        const izquierda = (cajaGrafica.left - cajaContenedor.left) + xRelativa * cajaGrafica.width;
        const arriba = (cajaGrafica.top - cajaContenedor.top) + (yViewBox / 250) * cajaGrafica.height;

        guia.style.left = izquierda + 'px';
        punto.style.left = izquierda + 'px';
        punto.style.top = arriba + 'px';
        // El globo no se sale por los lados de la gráfica
        globo.style.left = Math.min(Math.max(izquierda, 70), cajaContenedor.width - 70) + 'px';
        globo.style.top = arriba + 'px';

        globo.textContent = (fechas[indice] || '') + ' · ';
        const cantidad = document.createElement('strong');
        cantidad.textContent = ventas[indice] + (ventas[indice] === 1 ? ' boleto' : ' boletos');
        globo.appendChild(cantidad);

        mostrar(true);
    });

    contenedor.addEventListener('mouseleave', function () {
        mostrar(false);
    });
}
