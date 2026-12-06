package com.cine.cine.service;

import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Usuario;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.ReservaTemporalRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservaService {

    private final ReservaTemporalRepository reservaTemporalRepository;
    private final DetalleVentaRepository detalleVentaRepository;

    // Reserva los asientos durante 10 minutos.
    @Transactional
    public void reservar(Usuario usuario, Funcion funcion, List<String> asientos) {

        if (asientos == null || asientos.isEmpty()) {
            throw new IllegalArgumentException("Debe seleccionar al menos un asiento.");
        }

        // Elimina las reservas anteriores de este usuario para esta función.
        reservaTemporalRepository.deleteByUsuarioAndFuncion(usuario, funcion);

        LocalDateTime ahora = LocalDateTime.now();

        // Consulta los asientos que ya fueron vendidos.
        List<DetalleVenta> vendidos =
                detalleVentaRepository.findByFuncionAndAsientoIsNotNull(funcion);

        // Consulta las reservas temporales que siguen vigentes.
        List<ReservaTemporal> reservados =
                reservaTemporalRepository.findByFuncionAndVenceAfter(funcion, ahora);

        for (String asiento : asientos) {

            boolean estaVendido = vendidos.stream()
                    .anyMatch(d -> asiento.equalsIgnoreCase(d.getAsiento()));

            boolean reservadoPorOtro = reservados.stream()
                    .anyMatch(r -> asiento.equalsIgnoreCase(r.getAsiento())
                    && !r.getUsuario().getIdUsuario().equals(usuario.getIdUsuario()));

            if (estaVendido || reservadoPorOtro) {
                throw new IllegalStateException(
                        "El asiento " + asiento + " ya no está disponible.");
            }
        }

        // Guarda una reserva temporal por cada asiento.
        for (String asiento : asientos) {
            ReservaTemporal reserva = new ReservaTemporal();
            reserva.setUsuario(usuario);
            reserva.setFuncion(funcion);
            reserva.setAsiento(asiento);
            reserva.setVence(ahora.plusMinutes(10));

            reservaTemporalRepository.save(reserva);
        }
    }

    // Libera las reservas de un usuario para una función.
    @Transactional
    public void liberar(Usuario usuario, Funcion funcion) {
        reservaTemporalRepository.deleteByUsuarioAndFuncion(usuario, funcion);
    }

    // Devuelve los segundos restantes de la reserva.
    @Transactional(readOnly = true)
    public long getSegundosRestantes(Usuario usuario, Funcion funcion) {

        List<ReservaTemporal> reservas =
                reservaTemporalRepository.findByUsuarioAndFuncion(usuario, funcion);

        if (reservas.isEmpty()) {
            return 0;
        }

        LocalDateTime vencimiento = reservas.stream()
                .map(ReservaTemporal::getVence)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        if (vencimiento == null) {
            return 0;
        }

        long segundos = Duration.between(
                LocalDateTime.now(), vencimiento).getSeconds();

        return Math.max(segundos, 0);
    }

    @Transactional(readOnly = true)
    public boolean estaVigente(Usuario usuario, Funcion funcion) {
        return getSegundosRestantes(usuario, funcion) > 0;
    }

    // Elimina automáticamente las reservas vencidas cada minuto.
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void liberarVencidas() {
        reservaTemporalRepository.deleteByVenceBefore(LocalDateTime.now());
    }
}
