package com.cine.cine.controller;

import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.service.UsuarioService;
import com.cine.cine.service.VentaService;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/reporte")
@RequiredArgsConstructor
public class ReporteController {

    private final VentaService ventaService;
    private final UsuarioService usuarioService;

    @GetMapping
    public String reporte(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime hasta,
            Principal principal, Model model) {
        Usuario actual = usuarioService.getUsuarioPorCorreo(principal.getName());

        List<Venta> ventas = ventaService.getVentas(actual, desde, hasta, null, "PAGADA");

        double ingresosEntradas = ventaService.calcularIngresosEntradas(ventas);
        double ingresosSnacks = ventaService.calcularIngresosSnacks(ventas);

        model.addAttribute("cantidadVentas", ventas.size());
        model.addAttribute("ingresosEntradas", ingresosEntradas);
        model.addAttribute("ingresosSnacks", ingresosSnacks);
        model.addAttribute("ingresosTotal", ingresosEntradas + ingresosSnacks);
        model.addAttribute("entradasVendidas", ventaService.contarEntradas(ventas));
        model.addAttribute("peliculasTop", ventaService.getPeliculasMasVendidas(ventas));
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        return "reporte/reporte";
    }
}