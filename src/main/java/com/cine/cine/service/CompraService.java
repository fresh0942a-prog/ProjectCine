package com.cine.cine.service;

import com.cine.cine.domain.*;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.FuncionRepository;
import com.cine.cine.repository.ReservaTemporalRepository;
import com.cine.cine.repository.VentaRepository;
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
    private final ReservaTemporalRepository reservaTemporalRepository;
    private final VentaRepository ventaRepository;

    public CompraService(FuncionRepository funcionRepository, DetalleVentaRepository detalleVentaRepository,
            ReservaTemporalRepository reservaTemporalRepository, VentaRepository ventaRepository) {
        this.funcionRepository = funcionRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.reservaTemporalRepository = reservaTemporalRepository;
        this.ventaRepository = ventaRepository;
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
        // Asientos vendidos más los retenidos por otros clientes
        long vendidos = detalleVentaRepository.countByFuncionAndAsientoIsNotNull(funcion);
        long reservados = reservaTemporalRepository.countByFuncion(funcion);
        return calcularCapacidad(funcion) - (int) (vendidos + reservados);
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
        // 1. Asientos vendidos (solo interesa el código del asiento, ej: B3)
        List<String> ocupados = new ArrayList<>(detalleVentaRepository.findByFuncionAndAsientoIsNotNull(funcion).stream()
                .map(DetalleVenta::getAsiento)
                .toList());
        // 2. Asientos retenidos por otros clientes
        ocupados.addAll(reservaTemporalRepository.findByFuncion(funcion).stream()
                .map(ReservaTemporal::getAsiento)
                .toList());
        return ocupados;
    }

    // --- 3. Reserva temporal de asientos (HU-17) ---
    @Transactional
    public void liberarReservasCliente(Funcion funcion, Usuario usuario) {
        // Si el cliente vuelve a elegir asientos, se sueltan los que tenía retenidos en esta función
        reservaTemporalRepository.deleteByFuncionAndUsuario(funcion, usuario);
        reservaTemporalRepository.flush();
    }

    @Transactional
    public void reservarAsientos(Funcion funcion, List<String> asientos, int cantidad, Usuario usuario) {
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

        // 4. Los asientos ya vendidos no se pueden reservar
        List<String> vendidos = detalleVentaRepository.findByFuncionAndAsientoIsNotNull(funcion).stream()
                .map(DetalleVenta::getAsiento)
                .toList();

        // 5. Crear una reserva por asiento, desde ahora corre el tiempo
        for (String asiento : asientos) {
            if (vendidos.contains(asiento)) {
                throw new RuntimeException("El asiento " + asiento + " ya fue vendido.");
            }
            ReservaTemporal reserva = new ReservaTemporal();
            reserva.setAsiento(asiento);
            reserva.setVence(LocalDateTime.now().plusMinutes(MINUTOS_RESERVA));
            reserva.setUsuario(usuario);
            reserva.setFuncion(funcion);
            try {
                // El unique (id_funcion, asiento) impide que dos clientes tomen el mismo asiento
                reservaTemporalRepository.saveAndFlush(reserva);
            } catch (DataIntegrityViolationException e) {
                throw new IllegalStateException("El asiento " + asiento + " ya fue tomado por otro cliente.", e);
            }
        }
    }

    @Transactional
    public List<ReservaTemporal> obtenerReserva(Funcion funcion, Usuario usuario) {
        liberarReservasVencidas();
        List<ReservaTemporal> reservas = reservaTemporalRepository.findByFuncionAndUsuario(funcion, usuario);
        if (reservas.isEmpty()) {
            throw new RuntimeException("Su reserva expiró y los asientos fueron liberados. Seleccione sus asientos de nuevo.");
        }
        return reservas;
    }

    public long calcularSegundosRestantes(List<ReservaTemporal> reservas) {
        return Math.max(0, Duration.between(LocalDateTime.now(), reservas.get(0).getVence()).getSeconds());
    }

    public Double calcularTotalReserva(Funcion funcion, List<ReservaTemporal> reservas) {
        return funcion.getPrecio() * reservas.size();
    }

    public Double calcularTotal(List<DetalleVenta> detalles) {
        // Sumar el precio de todas las líneas de la venta
        return detalles.stream()
            .mapToDouble(d -> d.getPrecio() * d.getCantidad())
            .sum();
    }

    @Transactional
    public void cancelarReserva(Integer idFuncion, Usuario usuario) {
        // Al cancelar, los asientos se liberan de inmediato
        funcionRepository.findById(idFuncion)
            .ifPresent(funcion -> reservaTemporalRepository.deleteByFuncionAndUsuario(funcion, usuario));
    }

    // --- 4. Confirmar la compra ---
    @Transactional
    public Integer confirmarCompra(Funcion funcion, Usuario usuario) {
        // 1. Verificar que la reserva siga vigente (lanza excepción si expiró)
        List<ReservaTemporal> reservas = obtenerReserva(funcion, usuario);

        // 2. Registrar la venta como pagada (HU-08 agregará aquí el método de pago)
        Venta venta = new Venta();
        venta.setFecha(LocalDateTime.now());
        venta.setTotalEntradas(calcularTotalReserva(funcion, reservas));
        venta.setTotalSnacks(0.0);
        venta.setTotal(venta.getTotalEntradas());
        venta.setEstado(EstadoVenta.PAGADA);
        venta.setAsientos(String.join(", ", reservas.stream().map(ReservaTemporal::getAsiento).toList()));
        venta.setUsuario(usuario);
        venta.setFuncion(funcion);
        venta = ventaRepository.save(venta);

        // 3. Una línea de detalle por asiento, el asiento queda ocupado para la función
        for (ReservaTemporal reserva : reservas) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setIdVenta(venta.getIdVenta());
            detalle.setFecha(venta.getFecha());
            detalle.setAsiento(reserva.getAsiento());
            detalle.setCantidad(1);
            detalle.setPrecio(funcion.getPrecio());
            detalle.setUsuario(usuario);
            detalle.setFuncion(funcion);
            detalleVentaRepository.save(detalle);
        }

        // 4. La reserva temporal ya no hace falta
        reservaTemporalRepository.deleteAll(reservas);
        return venta.getIdVenta();
    }

    @Transactional(readOnly = true)
    public List<DetalleVenta> obtenerCompra(Integer idVenta, Usuario usuario) {
        return detalleVentaRepository.findByIdVentaAndUsuarioAndAsientoIsNotNull(idVenta, usuario);
    }

    private void liberarReservasVencidas() {
        // Las reservas que ya vencieron se borran y sus asientos quedan libres
        reservaTemporalRepository.deleteByVenceBefore(LocalDateTime.now());
        // Hibernate ejecuta los insert antes que los delete, por eso se fuerza el borrado aquí
        reservaTemporalRepository.flush();
    }
}