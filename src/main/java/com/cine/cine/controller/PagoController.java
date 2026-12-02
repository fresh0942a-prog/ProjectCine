/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cine.cine.controller;

/**
 *
 * @author barqu
 */
import com.cine.cine.domain.CompraSesion;
import com.cine.cine.domain.DatosPago;
import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.service.FuncionService;
import com.cine.cine.service.ReservaService;
import com.cine.cine.service.UsuarioService;
import com.cine.cine.service.VentaService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/compra")
@RequiredArgsConstructor
public class PagoController {

    private final VentaService ventaService;
    private final FuncionService funcionService;
    private final UsuarioService usuarioService;
    private final ReservaService reservaService;
    private final MessageSource messageSource;

    @GetMapping("/pago")
    public String resumen(HttpSession session, Principal principal, Model model) {
        CompraSesion compra = (CompraSesion) session.getAttribute("compra");
        if (compra == null || compra.getAsientos().isEmpty()) {
            return "redirect:/";
        }
        Funcion funcion = funcionService.getFuncion(compra.getIdFuncion()).orElse(null);
        if (funcion == null) {
            return "redirect:/";
        }
        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());
        long segundos = reservaService.getSegundosRestantes(usuario, funcion);
        if (segundos <= 0) {
            reservaService.liberar(usuario, funcion);
            compra.getAsientos().clear();
            return "redirect:/compra/rechazo?motivo=expirada";
        }
        List<DetalleVenta> detallesSnack = ventaService.getDetallesSnack(compra);
        double totalEntradas = ventaService.calcularTotalEntradas(compra, funcion);
        double totalSnacks = ventaService.calcularTotalSnacks(detallesSnack);
        model.addAttribute("compra", compra);
        model.addAttribute("funcion", funcion);
        model.addAttribute("detallesSnack", detallesSnack);
        model.addAttribute("totalSnacks", totalSnacks);
        model.addAttribute("total", totalEntradas + totalSnacks);
        model.addAttribute("segundos", segundos);
        return "pago/resumen";
    }

    @PostMapping("/pago")
    public String pagar(DatosPago datosPago, HttpSession session, Principal principal,
            RedirectAttributes redirectAttributes, Locale locale) {
        CompraSesion compra = (CompraSesion) session.getAttribute("compra");
        if (compra == null || compra.getAsientos().isEmpty()) {
            return "redirect:/";
        }
        Funcion funcion = funcionService.getFuncion(compra.getIdFuncion()).orElse(null);
        if (funcion == null) {
            return "redirect:/";
        }
        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());
        if (!reservaService.estaVigente(usuario, funcion)) {
            reservaService.liberar(usuario, funcion);
            compra.getAsientos().clear();
            return "redirect:/compra/rechazo?motivo=expirada";
        }
        String error = ventaService.validarPago(datosPago);
        if (error != null) {
            redirectAttributes.addFlashAttribute("error", messageSource.getMessage(error, null, locale));
            redirectAttributes.addFlashAttribute("metodoPago", datosPago.getMetodoPago());
            return "redirect:/compra/pago";
        }
        Venta venta;
        try {
            venta = ventaService.pagar(compra, usuario, funcion, datosPago);
        } catch (DataIntegrityViolationException e) {
            reservaService.liberar(usuario, funcion);
            compra.getAsientos().clear();
            return "redirect:/compra/rechazo?motivo=ocupado";
        }
        if ("RECHAZADA".equals(venta.getEstado())) {
            compra.getAsientos().clear();
            return "redirect:/compra/rechazo?motivo=pago";
        }
        session.removeAttribute("compra");
        return "redirect:/compra/comprobante/" + venta.getIdVenta();
    }

    @PostMapping("/cancelar")
    public String cancelar(HttpSession session, Principal principal) {
        CompraSesion compra = (CompraSesion) session.getAttribute("compra");
        session.removeAttribute("compra");
        if (compra == null) {
            return "redirect:/";
        }
        Funcion funcion = funcionService.getFuncion(compra.getIdFuncion()).orElse(null);
        if (funcion == null) {
            return "redirect:/";
        }
        reservaService.liberar(usuarioService.getUsuarioPorCorreo(principal.getName()), funcion);
        return "redirect:/cartelera/" + funcion.getPelicula().getEmpresa().getIdentificador();
    }

    @GetMapping("/rechazo")
    public String rechazo(@RequestParam(defaultValue = "pago") String motivo, HttpSession session, Model model) {
        CompraSesion compra = (CompraSesion) session.getAttribute("compra");
        String cartelera = "/";
        if (compra != null) {
            Funcion funcion = funcionService.getFuncion(compra.getIdFuncion()).orElse(null);
            if (funcion != null) {
                cartelera = "/cartelera/" + funcion.getPelicula().getEmpresa().getIdentificador();
            }
        }
        if (!motivo.equals("expirada") && !motivo.equals("ocupado")) {
            motivo = "pago";
        }
        model.addAttribute("motivo", motivo);
        model.addAttribute("hayCompra", compra != null);
        model.addAttribute("cartelera", cartelera);
        return "pago/rechazo";
    }
}