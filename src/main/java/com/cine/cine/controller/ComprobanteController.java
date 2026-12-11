package com.cine.cine.controller;

import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.VentaRepository;
import com.cine.cine.service.UsuarioService;
import com.cine.cine.service.VentaService;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/compra")
@RequiredArgsConstructor
public class ComprobanteController {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final UsuarioService usuarioService;
    private final VentaService ventaService;
    private final MessageSource messageSource;

    @GetMapping("/comprobante/{idVenta}")
    public String mostrarComprobante(
            @PathVariable Integer idVenta,
            Principal principal,
            Model model,
            RedirectAttributes redirect,
            Locale locale) {

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        Venta venta = ventaRepository.findById(idVenta).orElse(null);

        if (venta == null) {
            return "redirect:/";
        }

        boolean esDueno = venta.getUsuario().getIdUsuario().equals(usuario.getIdUsuario());
        boolean esAdministrador = ventaService.getVentaGestionable(usuario, idVenta) != null;
        if (!esDueno && !esAdministrador) {
            return "redirect:/";
        }

        if ("CANCELADA".equals(venta.getEstado())) {
            redirect.addFlashAttribute("error", messageSource.getMessage("cancelacion.comprobanteInvalido", null, locale));
            return esDueno ? "redirect:/mis-compras" : "redirect:/venta/listado";
        }

        if (!"PAGADA".equals(venta.getEstado())) {
            return "redirect:/";
        }

        List<DetalleVenta> detalles = detalleVentaRepository.findByVenta(venta);

        model.addAttribute("venta", venta);
        model.addAttribute("detalles", detalles);

        return "compra/comprobante";
    }
}