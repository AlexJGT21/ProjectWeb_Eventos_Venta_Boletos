/*
 * Confirmación de compra (confirmacionPago.html)
 *
 * Botón "Descargar boletos en PDF": abre la ventana de impresión del navegador (BOM: window.print).
 * La hoja @media print de confirmacion-pago.css deja solo los boletos, uno por hoja,
 * así el usuario puede elegir "Guardar como PDF".
 */
document.addEventListener('DOMContentLoaded', function () {
    const botonDescargar = document.getElementById('btn-descargar-boletos');
    if (!botonDescargar) {
        return;
    }

    botonDescargar.addEventListener('click', function () {
        // El navegador usa el título de la página como nombre sugerido del PDF
        const tituloOriginal = document.title;
        const codigoPedido = document.querySelector('.order-number');
        if (codigoPedido) {
            document.title = 'Boletos Konticket ' + codigoPedido.textContent.trim();
        }

        // Al cerrar la ventana de impresión se regresa el título original
        window.addEventListener('afterprint', function () {
            document.title = tituloOriginal;
        }, { once: true });

        window.print();
    });
});
