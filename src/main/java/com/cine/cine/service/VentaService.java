package com.cine.cine.service;

import com.cine.cine.domain.CompraSesion;
import com.cine.cine.domain.DatosPago;
import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Empresa;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.Pelicula;
import com.cine.cine.domain.Snack;
import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.PeliculaRepository;
import com.cine.cine.repository.SnackRepository;
import com.cine.cine.repository.VentaRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.LinkedHashMap;


@Service
@RequiredArgsConstructor
public class VentaService {

    public static final int HORAS_CANCELACION = 24;

    private static final LocalDateTime INICIO_TIEMPO = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime FIN_TIEMPO = LocalDateTime.of(2100, 1, 1, 0, 0);
       
    private static final int PELICULAS_TOP = 5;


    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final SnackRepository snackRepository;
    private final ReservaService reservaService;
    private final PeliculaRepository peliculaRepository;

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

    @Transactional(readOnly = true)
    public List<Venta> getVentas(Usuario actual, LocalDateTime desde, LocalDateTime hasta, Integer idPelicula, String estado) {
        List<Venta> resultado = new ArrayList<>();
        LocalDateTime inicio = desde != null ? desde : INICIO_TIEMPO;
        LocalDateTime fin = hasta != null ? hasta : FIN_TIEMPO;
     
        List<Venta> ventas;
        if ("ADMIN_GENERAL".equals(actual.getRol())) {
            ventas = ventaRepository.findByFechaBetweenOrderByFechaDesc(inicio, fin);
        } else if ("ADMIN".equals(actual.getRol()) && actual.getEmpresa() != null) {
            ventas = ventaRepository.findByFuncion_Pelicula_EmpresaAndFechaBetweenOrderByFechaDesc(
                    actual.getEmpresa(), inicio, fin);
        } else {
            return resultado;
        }

        for (Venta venta : ventas) {
            if (idPelicula != null && !idPelicula.equals(venta.getFuncion().getPelicula().getIdPelicula())) {
                continue;
            }
            if (estado != null && !estado.isBlank() && !estado.equals(venta.getEstado())) {
                continue;
            }
            resultado.add(venta);
        }
        return resultado;
    }

    @Transactional(readOnly = true)
    public Venta getVentaGestionable(Usuario actual, Integer idVenta) {
        if (idVenta == null) {
            return null;
        }
        Venta venta = ventaRepository.findById(idVenta).orElse(null);
        if (venta == null) {
            return null;
        }
        if ("ADMIN_GENERAL".equals(actual.getRol())) {
            return venta;
        }
        Empresa empresaVenta = venta.getFuncion().getPelicula().getEmpresa();
        boolean mismaEmpresa = "ADMIN".equals(actual.getRol())
                && actual.getEmpresa() != null
                && empresaVenta != null
                && actual.getEmpresa().getIdEmpresa().equals(empresaVenta.getIdEmpresa());
        return mismaEmpresa ? venta : null;
    }

    @Transactional(readOnly = true)
    public List<DetalleVenta> getDetalles(Venta venta) {
        return detalleVentaRepository.findByVenta(venta);
    }

    @Transactional(readOnly = true)
    public List<Pelicula> getPeliculasParaFiltro(Usuario actual) {
        List<Pelicula> resultado = new ArrayList<>();
        for (Pelicula pelicula : peliculaRepository.findAll()) {
            boolean general = "ADMIN_GENERAL".equals(actual.getRol());
            boolean mismaEmpresa = actual.getEmpresa() != null
                    && pelicula.getEmpresa() != null
                    && actual.getEmpresa().getIdEmpresa().equals(pelicula.getEmpresa().getIdEmpresa());
            if (general || mismaEmpresa) {
                resultado.add(pelicula);
            }
        }
        return resultado;
    }


    @Transactional(readOnly = true)
    public Venta getVentaCancelable(Usuario actual, Integer idVenta) {
        Venta venta = null;
        if (idVenta != null) {
            venta = ventaRepository.findById(idVenta).orElse(null);
        }
        if (venta == null || !venta.getUsuario().getIdUsuario().equals(actual.getIdUsuario())) {
            throw new IllegalArgumentException("cancelacion.errorNoExiste");
        }
        if (!"PAGADA".equals(venta.getEstado())) {
            throw new IllegalStateException("cancelacion.errorEstado");
        }
        LocalDateTime inicio = venta.getFuncion().getFechaHora();
        LocalDateTime ahora = LocalDateTime.now();
        if (!ahora.isBefore(inicio)) {
            throw new IllegalStateException("cancelacion.errorYaInicio");
        }
        if (ahora.isAfter(inicio.minusHours(HORAS_CANCELACION))) {
            throw new IllegalStateException("cancelacion.errorPlazo");
        }
        return venta;
    }

    public boolean puedeCancelar(Venta venta) {
        if (!"PAGADA".equals(venta.getEstado())) {
            return false;
        }
        LocalDateTime inicio = venta.getFuncion().getFechaHora();
        return !LocalDateTime.now().isAfter(inicio.minusHours(HORAS_CANCELACION));
    }

 
    @Transactional
    public void cancelar(Usuario actual, Integer idVenta) {
        Venta venta = getVentaCancelable(actual, idVenta);
        for (DetalleVenta detalle : detalleVentaRepository.findByVenta(venta)) {
            if (detalle.getAsiento() != null) {
                detalle.setAsiento(null);
                detalleVentaRepository.save(detalle);
            }
        }
        venta.setEstado("CANCELADA");
        ventaRepository.save(venta);
    }
    
    public double calcularIngresosEntradas(List<Venta> ventas) {
        double total = 0;
        for (Venta venta : ventas) {
            total += venta.getTotalEntradas();
        }
        return total;
    }

    public double calcularIngresosSnacks(List<Venta> ventas) {
        double total = 0;
        for (Venta venta : ventas) {
            total += venta.getTotalSnacks();
        }
        return total;
    }

    @Transactional(readOnly = true)
    public int contarEntradas(List<Venta> ventas) {
        int total = 0;
        for (Venta venta : ventas) {
            total += contarAsientos(venta);
        }
        return total;
    }

    @Transactional(readOnly = true)
    public Map<String, Integer> getPeliculasMasVendidas(List<Venta> ventas) {
        Map<String, Integer> conteo = new LinkedHashMap<>();
        for (Venta venta : ventas) {
            String titulo = venta.getFuncion().getPelicula().getTitulo();
            int asientos = contarAsientos(venta);
            if (conteo.containsKey(titulo)) {
                conteo.put(titulo, conteo.get(titulo) + asientos);
            } else {
                conteo.put(titulo, asientos);
            }
        }

        Map<String, Integer> top = new LinkedHashMap<>();
        while (top.size() < PELICULAS_TOP && top.size() < conteo.size()) {
            String mejor = null;
            for (Map.Entry<String, Integer> item : conteo.entrySet()) {
                if (top.containsKey(item.getKey())) {
                    continue;
                }
                if (mejor == null || item.getValue() > conteo.get(mejor)) {
                    mejor = item.getKey();
                }
            }
            top.put(mejor, conteo.get(mejor));
        }
        return top;
    }

    private int contarAsientos(Venta venta) {
        int total = 0;
        for (DetalleVenta detalle : detalleVentaRepository.findByVenta(venta)) {
            if (detalle.getAsiento() != null) {
                total += detalle.getCantidad();
            }
        }
        return total;
    }
}