package com.cine.cine.controller;

import com.cine.cine.domain.CompraSesion;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Snack;
import com.cine.cine.domain.Usuario;
import com.cine.cine.service.CompraService;
import com.cine.cine.service.FuncionService;
import com.cine.cine.service.ReservaService;
import com.cine.cine.service.SnackService;
import com.cine.cine.service.UsuarioService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final FuncionService funcionService;
    private final UsuarioService usuarioService;
    private final ReservaService reservaService;
    private final SnackService snackService;

    public CompraController(CompraService compraService, FuncionService funcionService, UsuarioService usuarioService,
            ReservaService reservaService, SnackService snackService) {
        this.compraService = compraService;
        this.funcionService = funcionService;
        this.usuarioService = usuarioService;
        this.reservaService = reservaService;
        this.snackService = snackService;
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
            return "redirect:/";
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
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);

            // La lógica transaccional ocurre en el servicio
            compraService.reservarAsientos(funcion, asientos, cantidad, obtenerUsuario());

            // Los asientos reservados pasan a la sesión para los snacks y el pago
            CompraSesion compra = new CompraSesion();
            compra.setIdFuncion(idFuncion);
            compra.setCantidad(cantidad);
            compra.setAsientos(asientos);
            session.setAttribute("compra", compra);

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

    // --- 5. CONTINUAR CON LOS SNACKS ---
    @PostMapping("/confirmar")
    public String confirmar(
            @RequestParam("idFuncion") Integer idFuncion,
            RedirectAttributes redirectAttributes) {
        try {
            Funcion funcion = compraService.obtenerFuncion(idFuncion);

            // La reserva debe seguir vigente para continuar (lanza excepción si expiró)
            compraService.obtenerReserva(funcion, obtenerUsuario());

            return "redirect:/compra/snacks";

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/entradas/" + idFuncion;
        }
    }

    // --- 6. VOLVER A ELEGIR ASIENTOS DESPUÉS DE UN RECHAZO O RESERVA VENCIDA ---
    @GetMapping("/asientos")
    public String volverAsientos(HttpSession session) {
        CompraSesion compra = (CompraSesion) session.getAttribute("compra");

        if (compra == null) {
            return "redirect:/";
        }

        return "redirect:/compra/asientos/" + compra.getIdFuncion() + "?cantidad=" + compra.getCantidad();
    }

    // Muestra los snacks disponibles para la empresa de la película.
    @GetMapping("/snacks")
    public String snacks(
            HttpSession session,
            Principal principal,
            Model model) {

        CompraSesion compra = (CompraSesion) session.getAttribute("compra");

        if (compra == null || compra.getAsientos().isEmpty()) {
            return "redirect:/";
        }

        Funcion funcion = funcionService.getFuncion(
                compra.getIdFuncion()).orElse(null);

        if (funcion == null) {
            session.removeAttribute("compra");
            return "redirect:/";
        }

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        if (!reservaService.estaVigente(usuario, funcion)) {
            reservaService.liberar(usuario, funcion);
            session.removeAttribute("compra");
            return "redirect:/compra/rechazo?motivo=expirada";
        }

        List<Snack> snacks = snackService.getSnacksPorEmpresa(
                funcion.getPelicula().getEmpresa());

        model.addAttribute("compra", compra);
        model.addAttribute("funcion", funcion);
        model.addAttribute("snacks", snacks);

        return "compra/snacks";
    }

    // Guarda las cantidades de snacks seleccionadas.
    @PostMapping("/snacks")
    public String guardarSnacks(
            @RequestParam Map<String, String> parametros,
            HttpSession session,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        CompraSesion compra = (CompraSesion) session.getAttribute("compra");

        if (compra == null || compra.getAsientos().isEmpty()) {
            return "redirect:/";
        }

        Funcion funcion = funcionService.getFuncion(
                compra.getIdFuncion()).orElse(null);

        if (funcion == null) {
            session.removeAttribute("compra");
            return "redirect:/";
        }

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        if (!reservaService.estaVigente(usuario, funcion)) {
            reservaService.liberar(usuario, funcion);
            session.removeAttribute("compra");
            return "redirect:/compra/rechazo?motivo=expirada";
        }

        List<Snack> disponibles = snackService.getSnacksPorEmpresa(
                funcion.getPelicula().getEmpresa());

        Map<Integer, Integer> seleccionados = new LinkedHashMap<>();

        for (Snack snack : disponibles) {

            String valor = parametros.get("cantidad_" + snack.getIdSnack());

            if (valor == null || valor.isBlank()) {
                continue;
            }

            try {
                int cantidad = Integer.parseInt(valor);

                if (cantidad < 0 || cantidad > 20) {
                    redirectAttributes.addFlashAttribute(
                            "error", "La cantidad de cada snack debe estar entre 0 y 20.");
                    return "redirect:/compra/snacks";
                }

                if (cantidad > 0) {
                    seleccionados.put(snack.getIdSnack(), cantidad);
                }

            } catch (NumberFormatException e) {
                redirectAttributes.addFlashAttribute(
                        "error", "La cantidad ingresada no es válida.");
                return "redirect:/compra/snacks";
            }
        }

        compra.setSnacks(seleccionados);
        session.setAttribute("compra", compra);

        return "redirect:/compra/pago";
    }

    private Usuario obtenerUsuario() {
        // Obtención del usuario autenticado, el username es el correo
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String correo = auth.getName();
        Usuario usuario = usuarioService.getUsuarioPorCorreo(correo);
        if (usuario == null) {
            throw new RuntimeException("Debe iniciar sesión para comprar entradas.");
        }
        return usuario;
    }
}