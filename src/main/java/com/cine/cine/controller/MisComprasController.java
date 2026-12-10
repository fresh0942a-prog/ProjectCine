package com.cine.cine.controller;

import com.cine.cine.domain.Usuario;
import com.cine.cine.domain.Venta;
import com.cine.cine.repository.VentaRepository;
import com.cine.cine.service.UsuarioService;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class MisComprasController {

    private final VentaRepository ventaRepository;
    private final UsuarioService usuarioService;

    @GetMapping("/mis-compras")
    public String listarCompras(Principal principal, Model model) {

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        List<Venta> compras = ventaRepository
                .findByUsuarioOrderByFechaDesc(usuario)
                .stream()
                .filter(venta -> "PAGADA".equals(venta.getEstado()))
                .toList();

        model.addAttribute("compras", compras);

        return "compra/mis-compras";
    }
}
