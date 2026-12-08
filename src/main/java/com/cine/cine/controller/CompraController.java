package com.cine.cine.controller;

import com.cine.cine.domain.Funcion;
import com.cine.cine.service.CompraService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/compra")
public class CompraController {

    private final CompraService compraService;

    public CompraController(CompraService compraService) {
        this.compraService = compraService;
    }

    // --- 1. CANTIDAD DE ENTRADAS (HU-03) ---
    @GetMapping("/entradas/{idFuncion}")
    public String entradas(
            @PathVariable("idFuncion") Integer idFuncion,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);

            model.addAttribute("funcion", funcion);
            model.addAttribute("capacidad", compraService.calcularCapacidad(funcion));
            model.addAttribute("disponibles", compraService.calcularDisponibles(funcion));

            return "compra/entradas";

        } catch (RuntimeException e) {
            // Función inexistente o que ya inició
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/cartelera";
        }
    }
}