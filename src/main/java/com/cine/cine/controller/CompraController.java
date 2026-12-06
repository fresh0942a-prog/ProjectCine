package com.cine.cine.controller;

import com.cine.cine.domain.CompraSesion;
import com.cine.cine.domain.DetalleVenta;
import com.cine.cine.domain.Funcion;
import com.cine.cine.domain.ReservaTemporal;
import com.cine.cine.domain.Snack;
import com.cine.cine.domain.Usuario;
import com.cine.cine.repository.DetalleVentaRepository;
import com.cine.cine.repository.ReservaTemporalRepository;
import com.cine.cine.service.FuncionService;
import com.cine.cine.service.ReservaService;
import com.cine.cine.service.SnackService;
import com.cine.cine.service.UsuarioService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/compra")
public class CompraController {

    private final FuncionService funcionService;
    private final UsuarioService usuarioService;
    private final ReservaService reservaService;
    private final SnackService snackService;
    private final DetalleVentaRepository detalleVentaRepository;
    private final ReservaTemporalRepository reservaTemporalRepository;

    public CompraController(
            FuncionService funcionService,
            UsuarioService usuarioService,
            ReservaService reservaService,
            SnackService snackService,
            DetalleVentaRepository detalleVentaRepository,
            ReservaTemporalRepository reservaTemporalRepository) {

        this.funcionService = funcionService;
        this.usuarioService = usuarioService;
        this.reservaService = reservaService;
        this.snackService = snackService;
        this.detalleVentaRepository = detalleVentaRepository;
        this.reservaTemporalRepository = reservaTemporalRepository;
    }

    // Muestra los asientos de una función.
    @GetMapping("/entradas/{idFuncion}")
    public String entradas(
            @PathVariable Integer idFuncion,
            Principal principal,
            Model model) {

        Funcion funcion = funcionService.getFuncion(idFuncion).orElse(null);

        if (funcion == null) {
            return "redirect:/";
        }

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        List<String> todos = generarAsientos(funcion);
        List<DetalleVenta> ventas =
                detalleVentaRepository.findByFuncionAndAsientoIsNotNull(funcion);

        List<ReservaTemporal> reservas =
                reservaTemporalRepository.findByFuncionAndVenceAfter(
                        funcion, LocalDateTime.now());

        List<String> ocupados = new ArrayList<>();
        for (DetalleVenta detalle : ventas) {
            if (detalle.getAsiento() != null) {
                ocupados.add(detalle.getAsiento());
            }
        }

        List<String> reservados = new ArrayList<>();
        for (ReservaTemporal reserva : reservas) {
            if (!reserva.getUsuario().getIdUsuario()
                    .equals(usuario.getIdUsuario())) {
                reservados.add(reserva.getAsiento());
            }
        }

        model.addAttribute("funcion", funcion);
        model.addAttribute("asientos", todos);
        model.addAttribute("ocupados", ocupados);
        model.addAttribute("reservados", reservados);

        return "compra/entradas";
    }

    // Recibe los asientos seleccionados y los reserva temporalmente.
    @PostMapping("/entradas/{idFuncion}")
    public String seleccionarEntradas(
            @PathVariable Integer idFuncion,
            @RequestParam(value = "asientos", required = false)
            List<String> asientos,
            Principal principal,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Funcion funcion = funcionService.getFuncion(idFuncion).orElse(null);

        if (funcion == null) {
            return "redirect:/";
        }

        if (asientos == null || asientos.isEmpty()) {
            redirectAttributes.addFlashAttribute(
                    "error", "Debe seleccionar al menos un asiento.");
            return "redirect:/compra/entradas/" + idFuncion;
        }

        // Evita asientos repetidos.
        asientos = new ArrayList<>(asientos.stream().distinct().toList());

        // Comprueba que todos los asientos pertenezcan a la sala.
        List<String> validos = generarAsientos(funcion);

        if (!validos.containsAll(asientos)) {
            redirectAttributes.addFlashAttribute(
                    "error", "La selección contiene asientos inválidos.");
            return "redirect:/compra/entradas/" + idFuncion;
        }

        Usuario usuario = usuarioService.getUsuarioPorCorreo(principal.getName());

        try {
            reservaService.reservar(usuario, funcion, asientos);
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/compra/entradas/" + idFuncion;
        }

        CompraSesion compra = new CompraSesion();
        compra.setIdFuncion(idFuncion);
        compra.setCantidad(asientos.size());
        compra.setAsientos(asientos);

        session.setAttribute("compra", compra);

        return "redirect:/compra/snacks";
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

    // Genera los identificadores de asientos según las filas y columnas de la sala.
    private List<String> generarAsientos(Funcion funcion) {

        List<String> asientos = new ArrayList<>();

        int filas = funcion.getSala().getFilas();
        int columnas = funcion.getSala().getAsientosPorFila();

        for (int fila = 0; fila < filas; fila++) {

            String letra = obtenerLetraFila(fila);

            for (int columna = 1; columna <= columnas; columna++) {
                asientos.add(letra + columna);
            }
        }

        return asientos;
    }

    // Permite generar filas A, B, ..., Z, AA, AB...
    private String obtenerLetraFila(int numero) {

        StringBuilder resultado = new StringBuilder();

        numero++;

        while (numero > 0) {
            numero--;
            resultado.insert(0, (char) ('A' + (numero % 26)));
            numero /= 26;
        }

        return resultado.toString();
    }
}
