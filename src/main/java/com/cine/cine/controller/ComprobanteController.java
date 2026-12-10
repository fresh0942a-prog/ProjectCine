
package com.cine.cine.controller;

import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.VentaRepository;
import com.cine.cine.service.UsuarioService;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/compra")
@RequiredArgsConstructor
public class ComprobanteController {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final UsuarioService usuarioService;

    @GetMapping("/comprobante/{idVenta}")
    public String mostrarComprobante(
            @PathVariable Integer idVenta,
            Principal principal,
            Model model) {

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        Venta venta = ventaRepository.findById(idVenta).orElse(null);

        if (venta == null || !venta.getUsuario().getIdUsuario()
                .equals(usuario.getIdUsuario())) {
            return "redirect:/";
        }

        if (!"PAGADA".equals(venta.getEstado())) {
            return "redirect:/";
        }

        List<com.cine.cine.domain.DetalleVenta> detalles
                = detalleVentaRepository.findByVenta(venta);

        model.addAttribute("venta", venta);
        model.addAttribute("detalles", detalles);

        return "compra/comprobante";
    }
}
