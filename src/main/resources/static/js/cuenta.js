/*
 * Inicio de sesión y registro (login-user.html, registro.html)
 *
 *  1. Botón 👁 para mostrar u ocultar la contraseña
 *  2. Registro: medidor de fuerza de la contraseña mientras se escribe
 *  3. Registro: aviso en vivo de si las dos contraseñas coinciden
 *
 * El servidor vuelve a validar todo (mínimo 8 caracteres y que coincidan).
 */
document.addEventListener('DOMContentLoaded', function () {
    iniciarMostrarContrasena();
    iniciarMedidorFuerza();
    iniciarCoincidencia();
});

// =====================================================================
// 1. Mostrar / ocultar contraseña
// =====================================================================

// Cada botón .toggle-password indica en aria-controls el id de su campo
function iniciarMostrarContrasena() {
    document.querySelectorAll('.toggle-password[aria-controls]').forEach(function (boton) {
        const campo = document.getElementById(boton.getAttribute('aria-controls'));
        if (!campo) {
            return;
        }
        boton.addEventListener('click', function () {
            const mostrar = campo.type === 'password';
            campo.type = mostrar ? 'text' : 'password';
            boton.textContent = mostrar ? '🙈' : '👁';
            boton.setAttribute('aria-label', mostrar ? 'Ocultar contraseña' : 'Mostrar contraseña');
            boton.setAttribute('aria-pressed', String(mostrar));
            campo.focus();
        });
    });
}

// =====================================================================
// 2. Fuerza de la contraseña
// =====================================================================

const NIVELES_FUERZA = [
    { texto: 'Muy débil: usa al menos 8 caracteres', clase: 'fuerza-muy-debil', ancho: 10 },
    { texto: 'Débil', clase: 'fuerza-debil', ancho: 30 },
    { texto: 'Regular', clase: 'fuerza-regular', ancho: 55 },
    { texto: 'Buena', clase: 'fuerza-buena', ancho: 80 },
    { texto: 'Excelente', clase: 'fuerza-excelente', ancho: 100 }
];

// Un punto por cada regla que cumple; menos de 8 caracteres siempre es "muy débil"
function nivelDeFuerza(contrasena) {
    if (contrasena.length < 8) {
        return 0;
    }
    let puntos = 0;
    if (contrasena.length >= 12) puntos++;
    if (/[a-z]/.test(contrasena) && /[A-Z]/.test(contrasena)) puntos++;
    if (/[0-9]/.test(contrasena)) puntos++;
    if (/[^A-Za-z0-9]/.test(contrasena)) puntos++;
    // 0-1 puntos: débil, 2: regular, 3: buena, 4: excelente
    return Math.max(1, puntos);
}

function iniciarMedidorFuerza() {
    const campo = document.getElementById('password');
    const medidor = document.getElementById('medidor-fuerza');
    const relleno = document.getElementById('fuerza-relleno');
    const texto = document.getElementById('fuerza-texto');
    if (!campo || !medidor || !relleno || !texto) {
        return;
    }

    campo.addEventListener('input', function () {
        if (campo.value.length === 0) {
            medidor.hidden = true;
            return;
        }
        const nivel = NIVELES_FUERZA[nivelDeFuerza(campo.value)];
        medidor.hidden = false;
        medidor.className = 'medidor-fuerza ' + nivel.clase;
        relleno.style.width = nivel.ancho + '%';
        texto.textContent = 'Seguridad: ' + nivel.texto;
    });
}

// =====================================================================
// 3. Las contraseñas coinciden
// =====================================================================

function iniciarCoincidencia() {
    const contrasena = document.getElementById('password');
    const confirmacion = document.getElementById('confirmPassword');
    const aviso = document.getElementById('coincidencia-texto');
    if (!contrasena || !confirmacion || !aviso) {
        return;
    }

    function revisar() {
        if (confirmacion.value.length === 0) {
            aviso.textContent = '';
            aviso.className = 'coincidencia-texto';
            confirmacion.setCustomValidity('');
            return;
        }
        const coinciden = confirmacion.value === contrasena.value;
        aviso.textContent = coinciden ? '✓ Las contraseñas coinciden' : '✗ Las contraseñas no coinciden';
        aviso.className = 'coincidencia-texto ' + (coinciden ? 'coinciden' : 'no-coinciden');
        // Mientras no coincidan, el navegador no deja enviar el formulario
        confirmacion.setCustomValidity(coinciden ? '' : 'Las contraseñas no coinciden.');
    }

    confirmacion.addEventListener('input', revisar);
    contrasena.addEventListener('input', revisar);
}
