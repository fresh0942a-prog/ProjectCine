/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cine.cine.service;

import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.Usuario;
import com.cine.cine.repository.ReservaTemporalRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservaService {

    private final ReservaTemporalRepository reservaTemporalRepository;

    // HU-17 (Emanuel): guarda una reserva de 10 minutos por cada asiento
    @Transactional
    public void reservar(Usuario usuario, Funcion funcion, List<String> asientos) {
    }

    // HU-17 (Emanuel): borra las reservas del usuario en esa funcion
    @Transactional
    public void liberar(Usuario usuario, Funcion funcion) {
    }

    // HU-17 (Emanuel): segundos que le quedan a la reserva del usuario, 0 si no tiene o ya vencio
    @Transactional(readOnly = true)
    public long getSegundosRestantes(Usuario usuario, Funcion funcion) {
        return 600;
    }

    @Transactional(readOnly = true)
    public boolean estaVigente(Usuario usuario, Funcion funcion) {
        return getSegundosRestantes(usuario, funcion) > 0;
    }

    // HU-17 (Emanuel): borra las reservas vencidas; se llama con @Scheduled cada minuto
    @Transactional
    public void liberarVencidas() {
    }
}
