package com.cine.cine.controller;

import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.VentaRepository;
import com.cine.cine.service.UsuarioService;
import com.cine.cine.service.VentaService;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class MisComprasController {

    private final VentaRepository ventaRepository;
    private final UsuarioService usuarioService;
    private final VentaService ventaService;
    private final MessageSource messageSource;

    @GetMapping("/mis-compras")
    public String listarCompras(Principal principal, Model model) {

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        List<Venta> compras = new ArrayList<>();
        List<Integer> idsCancelables = new ArrayList<>();
        for (Venta venta : ventaRepository.findByUsuarioOrderByFechaDesc(usuario)) {
            if ("PAGADA".equals(venta.getEstado()) || "CANCELADA".equals(venta.getEstado())) {
                compras.add(venta);
            }
            if (ventaService.puedeCancelar(venta)) {
                idsCancelables.add(venta.getIdVenta());
            }
        }

        model.addAttribute("compras", compras);
        model.addAttribute("idsCancelables", idsCancelables);

        return "compra/mis-compras";
    }

    @GetMapping("/mis-compras/cancelar/{idVenta}")
    public String confirmarCancelacion(@PathVariable Integer idVenta, Principal principal,
            Model model, RedirectAttributes redirect, Locale locale) {
        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());
        try {
            model.addAttribute("venta", ventaService.getVentaCancelable(usuario, idVenta));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", messageSource.getMessage(e.getMessage(), null, locale));
            return "redirect:/mis-compras";
        } catch (IllegalStateException e) {
            redirect.addFlashAttribute("error", messageSource.getMessage(e.getMessage(), null, locale));
            return "redirect:/mis-compras";
        }
        return "compra/cancelar";
    }

    @PostMapping("/mis-compras/cancelar/{idVenta}")
    public String cancelar(@PathVariable Integer idVenta, Principal principal,
            RedirectAttributes redirect, Locale locale) {
        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());
        try {
            ventaService.cancelar(usuario, idVenta);
            redirect.addFlashAttribute("todoOk", messageSource.getMessage("cancelacion.exito", null, locale));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", messageSource.getMessage(e.getMessage(), null, locale));
        } catch (IllegalStateException e) {
            redirect.addFlashAttribute("error", messageSource.getMessage(e.getMessage(), null, locale));
        }
        return "redirect:/mis-compras";
    }
}