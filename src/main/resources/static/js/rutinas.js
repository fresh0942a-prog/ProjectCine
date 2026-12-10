/* 
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Other/javascript.js to edit this template
 */


document.addEventListener('DOMContentLoaded', function () {
    const temporizador = document.getElementById('temporizador');
    if (temporizador === null) {
        return;
    }
    let segundos = parseInt(temporizador.dataset.segundos);

    function mostrar() {
        const minutos = Math.floor(segundos / 60);
        const resto = segundos % 60;
        temporizador.textContent = String(minutos).padStart(2, '0') + ':' + String(resto).padStart(2, '0');
    }

    mostrar();
    const intervalo = setInterval(function () {
        segundos--;
        if (segundos <= 0) {
            clearInterval(intervalo);
            window.location.href = temporizador.dataset.url;
        } else {
            mostrar();
        }
    }, 1000);
});