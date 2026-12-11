package com.cine.cine.controller;

import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.service.UsuarioService;
import com.cine.cine.service.VentaService;
import java.security.Principal;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/venta")
@RequiredArgsConstructor
public class VentaController {

    private final VentaService ventaService;
    private final UsuarioService usuarioService;

    @GetMapping("/listado")
    public String listado(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime hasta,
            @RequestParam(required = false) Integer idPelicula,
            @RequestParam(required = false) String estado,
            Principal principal, Model model) {
        Usuario actual = usuarioService.getUsuarioPorCorreo(principal.getName());
        model.addAttribute("ventas", ventaService.getVentas(actual, desde, hasta, idPelicula, estado));
        model.addAttribute("peliculas", ventaService.getPeliculasParaFiltro(actual));
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("idPelicula", idPelicula);
        model.addAttribute("estado", estado);
        return "venta/listado";
    }

    @GetMapping("/detalle/{idVenta}")
    public String detalle(@PathVariable Integer idVenta, Principal principal, Model model) {
        Usuario actual = usuarioService.getUsuarioPorCorreo(principal.getName());
        Venta venta = ventaService.getVentaGestionable(actual, idVenta);
        if (venta == null) {
            return "redirect:/venta/listado";
        }
        model.addAttribute("venta", venta);
        model.addAttribute("detalles", ventaService.getDetalles(venta));
        return "venta/detalle";
    }
}