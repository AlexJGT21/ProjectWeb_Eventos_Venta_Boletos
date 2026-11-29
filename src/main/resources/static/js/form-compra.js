/*
 * Formulario de pago (formCompraBoletos.html)
 *
 *  1. Correos iguales y formato de la tarjeta y del vencimiento mientras se escribe (antes estaba dentro del HTML)
 *  2. Validación de la tarjeta: detecta la marca (Visa, Mastercard, Amex, Carnet) y aplica el algoritmo de Luhn
 *  3. Temporizador para completar la compra (BOM: setInterval, location, document.title, visibilitychange)
 *  4. Aviso antes de salir si ya se escribieron datos (BOM: beforeunload)
 *
 * Esto solo ayuda al usuario. El servidor vuelve a validar todo, incluido el tiempo para pagar.
 */
document.addEventListener('DOMContentLoaded', function () {
    const formulario = document.getElementById('checkout-form');
    if (!formulario) {
        return;
    }

    const campoCorreo = document.getElementById('email');
    const campoConfirmacion = document.getElementById('confirmEmail');
    const campoTarjeta = document.getElementById('cardNumber');
    const campoVencimiento = document.getElementById('cardExp');
    const campoCvv = document.getElementById('cardCvv');
    const botonPagar = document.getElementById('btn-pagar');

    let datosCapturados = false; // true en cuanto el usuario escribe algo
    let enviando = false;        // true cuando el formulario ya se está enviando
    let tiempoAgotado = false;   // true cuando el temporizador llega a 0

    // =====================================================================
    // 1. Correos y formato de los campos
    // =====================================================================

    campoConfirmacion.addEventListener('input', function () {
        this.setCustomValidity('');
    });

    // Formato MM/AA mientras se escribe
    campoVencimiento.addEventListener('input', function () {
        const v = this.value.replace(/\D/g, '').slice(0, 4);
        this.value = v.length > 2 ? v.slice(0, 2) + '/' + v.slice(2) : v;
        mostrarError(this, '');
    });

    campoVencimiento.addEventListener('blur', function () {
        if (this.value) {
            validarVencimiento();
        }
    });

    // =====================================================================
    // 2. Tarjeta: marca, formato y algoritmo de Luhn
    // =====================================================================

    // Prefijos (BIN) de tarjetas Carnet, la red mexicana
    const PREFIJOS_CARNET = ['286900', '502275', '5062', '5063', '588772', '604646',
        '627535', '636318', '636379', '639388', '639484', '639559'];

    // Carnet va primero porque algunos de sus prefijos empiezan con 5 o 6, como otras marcas
    const MARCAS = [
        {
            nombre: 'carnet', texto: 'Carnet', largos: [16], cvv: 3, grupos: [4, 4, 4, 4],
            coincide: numero => PREFIJOS_CARNET.some(prefijo => numero.startsWith(prefijo))
        },
        {
            nombre: 'amex', texto: 'American Express', largos: [15], cvv: 4, grupos: [4, 6, 5],
            coincide: numero => /^3[47]/.test(numero)
        },
        {
            nombre: 'visa', texto: 'Visa', largos: [13, 16, 19], cvv: 3, grupos: [4, 4, 4, 4, 3],
            coincide: numero => numero.startsWith('4')
        },
        {
            nombre: 'mastercard', texto: 'Mastercard', largos: [16], cvv: 3, grupos: [4, 4, 4, 4],
            coincide: numero => prefijoEntre(numero, 2, 51, 55) || prefijoEntre(numero, 4, 2221, 2720)
        }
    ];
    const GRUPOS_POR_DEFECTO = [4, 4, 4, 4, 3];

    function soloDigitos(texto) {
        return texto.replace(/\D/g, '');
    }

    // true si los primeros "digitos" números del número de tarjeta están entre min y max
    function prefijoEntre(numero, digitos, min, max) {
        if (numero.length < digitos) {
            return false;
        }
        const prefijo = parseInt(numero.slice(0, digitos), 10);
        return prefijo >= min && prefijo <= max;
    }

    function detectarMarca(numero) {
        return MARCAS.find(marca => marca.coincide(numero)) || null;
    }

    /*
     * Algoritmo de Luhn (el que usan todas las tarjetas para detectar errores de captura):
     * de derecha a izquierda se duplica un dígito sí y uno no; si el doble pasa de 9 se le resta 9.
     * El número es válido si la suma de todos los dígitos termina en 0.
     * Ejemplo de prueba que sí pasa: 4242 4242 4242 4242
     */
    function pasaLuhn(numero) {
        let suma = 0;
        let duplicar = false;
        for (let i = numero.length - 1; i >= 0; i--) {
            let digito = parseInt(numero.charAt(i), 10);
            if (duplicar) {
                digito = digito * 2;
                if (digito > 9) {
                    digito = digito - 9;
                }
            }
            suma += digito;
            duplicar = !duplicar;
        }
        return numero.length > 0 && suma % 10 === 0;
    }

    // Separa el número en bloques: 0000 0000 0000 0000 (Amex: 0000 000000 00000)
    function formatearNumero(numero, grupos) {
        const partes = [];
        let inicio = 0;
        for (const tamanio of grupos) {
            if (inicio >= numero.length) {
                break;
            }
            partes.push(numero.slice(inicio, inicio + tamanio));
            inicio += tamanio;
        }
        if (inicio < numero.length) {
            partes.push(numero.slice(inicio));
        }
        return partes.join(' ');
    }

    // Resalta en el formulario el logo de la marca detectada y atenúa los demás
    const insigniasMarca = document.querySelectorAll('.badge-card[data-marca]');

    function resaltarMarca(marca) {
        insigniasMarca.forEach(function (insignia) {
            const esLaMarca = marca !== null && insignia.dataset.marca === marca.nombre;
            insignia.classList.toggle('marca-activa', esLaMarca);
            insignia.classList.toggle('marca-atenuada', marca !== null && !esLaMarca);
        });
    }

    // Amex usa CVV de 4 dígitos; las demás, de 3
    function ajustarCvv(marca) {
        if (!campoCvv) {
            return;
        }
        if (marca) {
            campoCvv.maxLength = marca.cvv;
            campoCvv.pattern = '[0-9]{' + marca.cvv + '}';
            campoCvv.placeholder = marca.cvv === 4 ? '0000' : '000';
        } else {
            campoCvv.maxLength = 4;
            campoCvv.pattern = '[0-9]{3,4}';
            campoCvv.placeholder = '';
        }
    }

    campoTarjeta.addEventListener('input', function () {
        const marca = detectarMarca(soloDigitos(this.value));
        const largoMaximo = marca ? Math.max(...marca.largos) : 19;
        const numero = soloDigitos(this.value).slice(0, largoMaximo);

        this.value = formatearNumero(numero, marca ? marca.grupos : GRUPOS_POR_DEFECTO);
        resaltarMarca(marca);
        ajustarCvv(marca);
        mostrarError(this, '');
    });

    campoTarjeta.addEventListener('blur', function () {
        if (this.value) {
            validarTarjeta();
        }
    });

    // Botón "¿Qué es?" junto al CVV: muestra u oculta la explicación (sin salir del formulario)
    const botonAyudaCvv = document.getElementById('btn-ayuda-cvv');
    const ayudaCvv = document.getElementById('ayuda-cvv');
    if (botonAyudaCvv && ayudaCvv) {
        botonAyudaCvv.addEventListener('click', function () {
            ayudaCvv.hidden = !ayudaCvv.hidden;
            botonAyudaCvv.setAttribute('aria-expanded', String(!ayudaCvv.hidden));
        });
    }

    // Devuelve true si el número es válido; si no, muestra el error debajo del campo
    function validarTarjeta() {
        const numero = soloDigitos(campoTarjeta.value);
        const marca = detectarMarca(numero);
        let mensaje = '';

        if (marca && !marca.largos.includes(numero.length)) {
            mensaje = 'Una tarjeta ' + marca.texto + ' tiene ' + marca.largos.join(' o ') + ' dígitos.';
        } else if (numero.length < 13 || !pasaLuhn(numero)) {
            mensaje = 'El número de tarjeta no es válido. Revisa que esté bien escrito.';
        }

        mostrarError(campoTarjeta, mensaje);
        return mensaje === '';
    }

    // La fecha debe ser MM/AA y no estar vencida
    function validarVencimiento() {
        const valor = campoVencimiento.value;
        let mensaje = '';

        if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(valor)) {
            mensaje = 'Escribe la fecha como MM/AA.';
        } else {
            const mes = parseInt(valor.slice(0, 2), 10);
            const anio = parseInt(valor.slice(3), 10);
            const hoy = new Date();
            const anioActual = hoy.getFullYear() % 100;
            const mesActual = hoy.getMonth() + 1;

            if (anio < anioActual || (anio === anioActual && mes < mesActual)) {
                mensaje = 'La tarjeta está vencida.';
            } else if (anio > anioActual + 20) {
                mensaje = 'Revisa el año de vencimiento.';
            }
        }

        mostrarError(campoVencimiento, mensaje);
        return mensaje === '';
    }

    // Muestra (o borra, con mensaje vacío) el error debajo de un campo.
    // setCustomValidity hace que el navegador no deje enviar el formulario mientras haya error.
    function mostrarError(campo, mensaje) {
        campo.setCustomValidity(mensaje);
        campo.classList.toggle('campo-invalido', mensaje !== '');
        const textoError = document.getElementById(campo.id + '-error');
        if (textoError) {
            textoError.textContent = mensaje;
        }
    }

    // =====================================================================
    // Envío del formulario
    // =====================================================================

    formulario.addEventListener('submit', function (evento) {
        if (tiempoAgotado) {
            evento.preventDefault();
            return;
        }

        // Los dos correos deben coincidir antes de enviar
        const correo = campoCorreo.value.trim().toLowerCase();
        if (correo !== campoConfirmacion.value.trim().toLowerCase()) {
            evento.preventDefault();
            campoConfirmacion.setCustomValidity('Los correos no coinciden.');
            campoConfirmacion.reportValidity();
            return;
        }

        const tarjetaValida = validarTarjeta();
        const vencimientoValido = validarVencimiento();
        if (!tarjetaValida || !vencimientoValido) {
            evento.preventDefault();
            (tarjetaValida ? campoVencimiento : campoTarjeta).reportValidity();
            return;
        }

        // Evita el doble clic (dos cobros) y que se avise al salir de la página
        enviando = true;
        botonPagar.disabled = true;
        botonPagar.textContent = 'PROCESANDO PAGO...';
    });

    // =====================================================================
    // 3. Temporizador para completar la compra
    // =====================================================================

    const cajaTemporizador = document.getElementById('temporizador-pago');
    const textoTiempo = document.getElementById('tiempo-restante');

    if (cajaTemporizador && textoTiempo) {
        const segundos = parseInt(cajaTemporizador.dataset.segundos, 10) || 600;
        const urlExpirado = cajaTemporizador.dataset.urlExpirado;
        const tituloOriginal = document.title;

        // Se calcula contra la hora de término (y no restando 1 cada segundo) porque el navegador
        // hace más lentos los temporizadores cuando la pestaña no está visible
        const horaTermino = Date.now() + segundos * 1000;
        let intervalo = null;

        function dosDigitos(n) {
            return String(n).padStart(2, '0');
        }

        function actualizarTemporizador() {
            const restantes = Math.max(0, Math.ceil((horaTermino - Date.now()) / 1000));
            const texto = dosDigitos(Math.floor(restantes / 60)) + ':' + dosDigitos(restantes % 60);

            textoTiempo.textContent = texto;
            cajaTemporizador.classList.toggle('timer-urgente', restantes <= 60);

            // Si el usuario está en otra pestaña, el título de la pestaña muestra el tiempo que le queda
            document.title = document.hidden ? '⏱ ' + texto + ' · ' + tituloOriginal : tituloOriginal;

            if (restantes === 0) {
                terminarTiempo();
            }
        }

        function terminarTiempo() {
            clearInterval(intervalo);
            document.removeEventListener('visibilitychange', actualizarTemporizador);
            tiempoAgotado = true;
            document.title = tituloOriginal;

            botonPagar.disabled = true;
            cajaTemporizador.classList.remove('timer-urgente');
            cajaTemporizador.classList.add('timer-agotado');
            const textoCaja = cajaTemporizador.querySelector('.timer-text');
            if (textoCaja) {
                textoCaja.textContent = 'Se agotó el tiempo. Te regresamos a elegir tus boletos...';
            }

            // replace: así el botón "Atrás" no regresa a este formulario vencido
            setTimeout(function () {
                window.location.replace(urlExpirado);
            }, 2500);
        }

        intervalo = setInterval(actualizarTemporizador, 1000);
        document.addEventListener('visibilitychange', actualizarTemporizador);
        actualizarTemporizador();
    }

    // =====================================================================
    // 4. Aviso antes de salir si ya se escribieron datos
    // =====================================================================

    formulario.addEventListener('input', function () {
        datosCapturados = true;
    });

    window.addEventListener('beforeunload', function (evento) {
        if (datosCapturados && !enviando && !tiempoAgotado) {
            // El navegador muestra su propio mensaje ("¿Salir del sitio? Es posible que no se guarden los cambios")
            evento.preventDefault();
            evento.returnValue = '';
        }
    });
});
