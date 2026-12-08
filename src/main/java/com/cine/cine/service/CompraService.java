package com.cine.cine.service;

import com.cine.cine.domain.*;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.FuncionRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompraService {
    private static final int MINUTOS_RESERVA = 10;

    private final FuncionRepository funcionRepository;
    private final DetalleVentaRepository detalleVentaRepository;

    public CompraService(FuncionRepository funcionRepository, DetalleVentaRepository detalleVentaRepository) {
        this.funcionRepository = funcionRepository;
        this.detalleVentaRepository = detalleVentaRepository;
    }

    // --- 1. Función y disponibilidad (HU-03) ---
    @Transactional(readOnly = true)
    public Funcion obtenerFuncion(Integer idFuncion) {
        // 1. Buscar la función en BD
        Funcion funcion = funcionRepository.findById(idFuncion)
            .orElseThrow(() -> new RuntimeException("Función no encontrada."));

        // 2. Una función que ya inició no permite nuevas compras
        if (funcion.getFechaHora().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("La función ya inició, no se pueden comprar entradas.");
        }
        return funcion;
    }

    public int calcularCapacidad(Funcion funcion) {
        return funcion.getSala().getFilas() * funcion.getSala().getAsientosPorFila();
    }

    @Transactional
    public int calcularDisponibles(Funcion funcion) {
        liberarReservasVencidas();
        // Cuenta los asientos pagados y los retenidos por otros clientes
        long ocupados = detalleVentaRepository.countByFuncionAndAsientoIsNotNull(funcion);
        return calcularCapacidad(funcion) - (int) ocupados;
    }

    @Transactional
    public void validarCantidad(Funcion funcion, int cantidad) {
        if (cantidad <= 0) {
            throw new RuntimeException("Debe seleccionar al menos una entrada.");
        }
        if (cantidad > calcularDisponibles(funcion)) {
            throw new RuntimeException("No hay suficientes asientos disponibles para " + cantidad + " entradas.");
        }
    }

    private void liberarReservasVencidas() {
        // Las reservas con más de MINUTOS_RESERVA minutos se borran y sus asientos quedan libres
        detalleVentaRepository.deleteByEstadoAndFechaBefore(EstadoVenta.Reservada,
            LocalDateTime.now().minusMinutes(MINUTOS_RESERVA));
        // Hibernate ejecuta los insert antes que los delete, por eso se fuerza el borrado aquí
        detalleVentaRepository.flush();
    }
}