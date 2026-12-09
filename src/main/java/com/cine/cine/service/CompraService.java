package com.cine.cine.service;

import com.cine.cine.domain.*;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.FuncionRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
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

    // --- 2. Mapa de asientos (HU-04) ---
    public List<String> obtenerFilas(Sala sala) {
        List<String> filas = new ArrayList<>();
        for (int i = 0; i < sala.getFilas(); i++) {
            filas.add(String.valueOf((char) ('A' + i))); // Fila 0 = A, fila 1 = B...
        }
        return filas;
    }

    @Transactional
    public List<String> obtenerAsientosOcupados(Funcion funcion) {
        liberarReservasVencidas();
        return detalleVentaRepository.findByFuncionAndAsientoIsNotNull(funcion).stream()
                .map(DetalleVenta::getAsiento) // Solo interesa el código del asiento, ej: B3
                .toList();
    }

    // --- 3. Reserva temporal de asientos (HU-17) ---
    @Transactional
    public void liberarReservasCliente(Funcion funcion, Usuario usuario) {
        // Si el cliente vuelve a elegir asientos, se sueltan los que tenía retenidos en esta función
        detalleVentaRepository.deleteByFuncionAndUsuarioAndEstado(funcion, usuario, EstadoVenta.Reservada);
        detalleVentaRepository.flush();
    }

    @Transactional
    public Integer reservarAsientos(Funcion funcion, List<String> asientos, int cantidad, Usuario usuario) {
        // 1. La cantidad de asientos debe coincidir con la cantidad de entradas
        if (asientos == null || asientos.size() != cantidad) {
            throw new RuntimeException("Debe seleccionar exactamente " + cantidad + " asientos.");
        }

        // 2. Los asientos deben existir en la sala
        List<String> validos = new ArrayList<>();
        for (String fila : obtenerFilas(funcion.getSala())) {
            for (int numero = 1; numero <= funcion.getSala().getAsientosPorFila(); numero++) {
                validos.add(fila + numero);
            }
        }
        if (!validos.containsAll(asientos)) {
            throw new RuntimeException("Uno de los asientos seleccionados no existe en la sala.");
        }

        // 3. Liberar las reservas vencidas antes de guardar
        liberarReservasVencidas();

        // 4. Generar el número de venta (el siguiente al último registrado)
        DetalleVenta ultima = detalleVentaRepository.findTopByOrderByIdVentaDesc();
        Integer idVenta = (ultima == null) ? 1 : ultima.getIdVenta() + 1;

        // 5. Crear una línea por asiento con estado Reservada
        for (String asiento : asientos) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setIdVenta(idVenta);
            detalle.setFecha(LocalDateTime.now()); // Desde esta hora corre el tiempo de la reserva
            detalle.setAsiento(asiento);
            detalle.setCantidad(1);
            detalle.setPrecio(funcion.getPrecio());
            detalle.setUsuario(usuario);
            detalle.setFuncion(funcion);
            detalle.setEstado(EstadoVenta.Reservada);
            try {
                // El unique (id_funcion, asiento) impide que dos clientes tomen el mismo asiento
                detalleVentaRepository.saveAndFlush(detalle);
            } catch (DataIntegrityViolationException e) {
                throw new IllegalStateException("El asiento " + asiento + " ya fue tomado por otro cliente.", e);
            }
        }
        return idVenta;
    }

    @Transactional
    public List<DetalleVenta> obtenerReserva(Integer idVenta, Usuario usuario) {
        liberarReservasVencidas();
        List<DetalleVenta> detalles = detalleVentaRepository.findByIdVentaAndUsuarioAndEstado(idVenta, usuario, EstadoVenta.Reservada);
        if (detalles.isEmpty()) {
            throw new RuntimeException("Su reserva expiró y los asientos fueron liberados. Seleccione sus asientos de nuevo.");
        }
        return detalles;
    }

    public long calcularSegundosRestantes(List<DetalleVenta> detalles) {
        LocalDateTime vence = detalles.get(0).getFecha().plusMinutes(MINUTOS_RESERVA);
        return Math.max(0, Duration.between(LocalDateTime.now(), vence).getSeconds());
    }

    public Double calcularTotal(List<DetalleVenta> detalles) {
        // Sumar el precio de todas las líneas de la venta
        return detalles.stream()
            .mapToDouble(d -> d.getPrecio() * d.getCantidad())
            .sum();
    }

    @Transactional
    public void cancelarReserva(Integer idVenta, Usuario usuario) {
        // Al cancelar, los asientos se liberan de inmediato
        detalleVentaRepository.deleteAll(
            detalleVentaRepository.findByIdVentaAndUsuarioAndEstado(idVenta, usuario, EstadoVenta.Reservada));
    }

    // --- 4. Confirmar la compra ---
    @Transactional
    public void confirmarCompra(Integer idVenta, Usuario usuario) {
        // 1. Verificar que la reserva siga vigente (lanza excepción si expiró)
        List<DetalleVenta> detalles = obtenerReserva(idVenta, usuario);

        // 2. Los asientos pasan a Pagada (HU-08 agregará aquí el proceso de pago)
        for (DetalleVenta detalle : detalles) {
            detalle.setEstado(EstadoVenta.Pagada);
            detalle.setFecha(LocalDateTime.now());
            detalleVentaRepository.save(detalle);
        }
    }

    @Transactional(readOnly = true)
    public List<DetalleVenta> obtenerCompra(Integer idVenta, Usuario usuario) {
        return detalleVentaRepository.findByIdVentaAndUsuarioAndEstado(idVenta, usuario, EstadoVenta.Pagada);
    }

    private void liberarReservasVencidas() {
        // Las reservas con más de MINUTOS_RESERVA minutos se borran y sus asientos quedan libres
        detalleVentaRepository.deleteByEstadoAndFechaBefore(EstadoVenta.Reservada,
            LocalDateTime.now().minusMinutes(MINUTOS_RESERVA));
        // Hibernate ejecuta los insert antes que los delete, por eso se fuerza el borrado aquí
        detalleVentaRepository.flush();
    }
}