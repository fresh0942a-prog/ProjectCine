package com.cine.cine.controller;

import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Usuario;
import com.cine.cine.service.CompraService;
import com.cine.cine.service.UsuarioService;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/compra")
public class CompraController {

    private final CompraService compraService;
    private final UsuarioService usuarioService;

    public CompraController(CompraService compraService, UsuarioService usuarioService) {
        this.compraService = compraService;
        this.usuarioService = usuarioService;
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

    // --- 2. SELECCIÓN DE ASIENTOS (HU-04) ---
    @GetMapping("/asientos/{idFuncion}")
    public String asientos(
            @PathVariable("idFuncion") Integer idFuncion,
            @RequestParam("cantidad") int cantidad,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);

            // 1. Si el cliente regresa a esta pantalla se liberan sus asientos retenidos
            compraService.liberarReservasCliente(funcion, obtenerUsuario());

            // 2. Verificar que existan espacios para la cantidad pedida
            compraService.validarCantidad(funcion, cantidad);

            // 3. Datos para dibujar la sala
            model.addAttribute("funcion", funcion);
            model.addAttribute("cantidad", cantidad);
            model.addAttribute("filas", compraService.obtenerFilas(funcion.getSala()));
            model.addAttribute("ocupados", compraService.obtenerAsientosOcupados(funcion));

            return "compra/asientos";

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/entradas/" + idFuncion;
        }
    }

    // --- 3. RESERVAR LOS ASIENTOS (HU-17) ---
    @PostMapping("/reservar")
    public String reservar(
            @RequestParam("idFuncion") Integer idFuncion,
            @RequestParam("cantidad") int cantidad,
            @RequestParam(value = "asientos", required = false) List<String> asientos,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);

            // La lógica transaccional ocurre en el servicio
            compraService.reservarAsientos(funcion, asientos, cantidad, obtenerUsuario());

            return "redirect:/compra/resumen/" + idFuncion;

        } catch (RuntimeException e) {
            // Cantidad distinta, asiento inexistente o tomado por otro cliente
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/asientos/" + idFuncion + "?cantidad=" + cantidad;
        }
    }

    // --- 4. RESUMEN CON EL TIEMPO RESTANTE DE LA RESERVA ---
    @GetMapping("/resumen/{idFuncion}")
    public String resumen(
            @PathVariable("idFuncion") Integer idFuncion,
            Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);
            List<ReservaTemporal> reservas = compraService.obtenerReserva(funcion, obtenerUsuario());

            model.addAttribute("idFuncion", idFuncion);
            model.addAttribute("funcion", funcion);
            model.addAttribute("detalles", reservas);
            model.addAttribute("total", compraService.calcularTotalReserva(funcion, reservas));
            model.addAttribute("segundosRestantes", compraService.calcularSegundosRestantes(reservas));

            return "compra/resumen";

        } catch (RuntimeException e) {
            // La reserva expiró
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/entradas/" + idFuncion;
        }
    }

    // --- 5. CANCELAR, LOS ASIENTOS SE LIBERAN DE INMEDIATO ---
    @PostMapping("/cancelar")
    public String cancelar(@RequestParam("idFuncion") Integer idFuncion) {
        compraService.cancelarReserva(idFuncion, obtenerUsuario());
        return "redirect:/cartelera";
    }

    // --- 6. CONFIRMAR LA COMPRA ---
    @PostMapping("/confirmar")
    public String confirmar(
            @RequestParam("idFuncion") Integer idFuncion,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);
            Integer idVenta = compraService.confirmarCompra(funcion, obtenerUsuario());
            return "redirect:/compra/confirmacion/" + idVenta;

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/entradas/" + idFuncion;
        }
    }

    // --- 7. COMPRA REGISTRADA ---
    @GetMapping("/confirmacion/{idVenta}")
    public String confirmacion(@PathVariable("idVenta") Integer idVenta, Model model) {
        List<DetalleVenta> detalles = compraService.obtenerCompra(idVenta, obtenerUsuario());

        if (detalles.isEmpty()) {
            // La venta no existe o no pertenece al cliente
            return "redirect:/cartelera";
        }

        model.addAttribute("idVenta", idVenta);
        model.addAttribute("funcion", detalles.get(0).getFuncion());
        model.addAttribute("detalles", detalles);
        model.addAttribute("total", compraService.calcularTotal(detalles));

        return "compra/confirmacion";
    }

    private Usuario obtenerUsuario() {
        // Obtención del usuario autenticado, el username es el correo
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String correo = auth.getName();
        return usuarioService.getUsuarioPorCorreo(correo)
            .orElseThrow(() -> new RuntimeException("Debe iniciar sesión para comprar entradas."));
    }
}