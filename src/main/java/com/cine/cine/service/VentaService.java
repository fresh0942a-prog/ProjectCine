/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cine.cine.service;

/**
 *
 * @author barqu
 */
import com.cine.cine.domain.CompraSesion;
import com.cine.cine.domain.DatosPago;
import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.Snack;
import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.SnackRepository;
import com.cine.cine.repository.VentaRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final SnackRepository snackRepository;
    private final ReservaService reservaService;

    // Crea una fila por snack
    @Transactional(readOnly = true)
    public List<DetalleVenta> getDetallesSnack(CompraSesion compra) {
        List<DetalleVenta> detalles = new ArrayList<>();
        for (Map.Entry<Integer, Integer> item : compra.getSnacks().entrySet()) {
            Snack snack = snackRepository.findById(item.getKey()).orElse(null);
            if (snack != null && item.getValue() > 0) {
                DetalleVenta detalle = new DetalleVenta();
                detalle.setSnack(snack);
                detalle.setCantidad(item.getValue());
                detalle.setPrecio(snack.getPrecio());
                detalles.add(detalle);
            }
        }
        return detalles;
    }

    public double calcularTotalEntradas(CompraSesion compra, Funcion funcion) {
        return funcion.getPrecio() * compra.getAsientos().size();
    }

    public double calcularTotalSnacks(List<DetalleVenta> detallesSnack) {
        double total = 0;
        for (DetalleVenta detalle : detallesSnack) {
            total += detalle.getPrecio() * detalle.getCantidad();
        }
        return total;
    }

    //Revisa el estado de los datos (sison nulos o estan bien) y devuelven el mensaje del error
    public String validarPago(DatosPago datos) {
        if ("TARJETA".equals(datos.getMetodoPago())) {
            if (datos.getNombreTarjeta() == null || datos.getNombreTarjeta().isBlank()) {
                return "pago.errorNombre";
            }
            if (datos.getNumeroTarjeta() == null || !datos.getNumeroTarjeta().replace(" ", "").matches("\\d{16}")) {
                return "pago.errorTarjeta";
            }
            if (datos.getVencimiento() == null || !datos.getVencimiento().matches("(0[1-9]|1[0-2])/\\d{2}")) {
                return "pago.errorVencimiento";
            }
            if (datos.getCvv() == null || !datos.getCvv().matches("\\d{3}")) {
                return "pago.errorCvv";
            }
            return null;
        }
        if ("SINPE".equals(datos.getMetodoPago())) {
            if (datos.getTelefono() == null || !datos.getTelefono().matches("\\d{8}")) {
                return "pago.errorTelefono";
            }
            if (datos.getReferencia() == null || !datos.getReferencia().matches("\\d{6,20}")) {
                return "pago.errorReferencia";
            }
            return null;
        }
        return "pago.errorMetodo";
    }

    // Simulacion de pago con tarjeta
    public boolean esAprobado(String numero) {
        return !numero.endsWith("0000");
    }

    @Transactional
    public Venta pagar(CompraSesion compra, Usuario usuario, Funcion funcion, DatosPago datos) {
        List<DetalleVenta> detallesSnack = getDetallesSnack(compra);
        String numero = datos.getNumero();

        Venta venta = new Venta();
        venta.setFecha(LocalDateTime.now());
        venta.setUsuario(usuario);
        venta.setFuncion(funcion);
        venta.setAsientos(String.join(", ", compra.getAsientos()));
        venta.setTotalEntradas(calcularTotalEntradas(compra, funcion));
        venta.setTotalSnacks(calcularTotalSnacks(detallesSnack));
        venta.setTotal(venta.getTotalEntradas() + venta.getTotalSnacks());
        venta.setMetodoPago(datos.getMetodoPago());
        venta.setReferenciaPago(numero.substring(numero.length() - 4));

        if (!esAprobado(numero)) {
            venta.setEstado("RECHAZADA");
            ventaRepository.save(venta);
            reservaService.liberar(usuario, funcion);
            return venta;
        }

        venta.setEstado("PAGADA");
        venta = ventaRepository.save(venta);
        venta.setCodigoComprobante(String.format("CMP-%06d", venta.getIdVenta()));
        ventaRepository.save(venta);

        //usa una fila por asiento, si ya esta comprado o reservado devuelve un mensaje de excepcion
        for (String asiento : compra.getAsientos()) {
            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(venta);
            detalle.setFecha(venta.getFecha());
            detalle.setAsiento(asiento);
            detalle.setCantidad(1);
            detalle.setPrecio(funcion.getPrecio());
            detalle.setUsuario(usuario);
            detalle.setFuncion(funcion);
            detalleVentaRepository.save(detalle);
        }
        // crea una fila por snack
        for (DetalleVenta detalle : detallesSnack) {
            detalle.setVenta(venta);
            detalle.setFecha(venta.getFecha());
            detalle.setUsuario(usuario);
            detalle.setFuncion(funcion);
            detalleVentaRepository.save(detalle);
        }
        reservaService.liberar(usuario, funcion);
        return venta;
    }
}