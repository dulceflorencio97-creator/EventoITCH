package com.example.prueba.controladores;

import com.example.prueba.modelos.Usuario;
import com.example.prueba.servicios.UsuarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.validation.BindingResult;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;

@Controller
public class UsuarioController {
    private final UsuarioService usuarios;
    public UsuarioController(UsuarioService usuarios) { this.usuarios = usuarios; }

    @InitBinder("usuario")
    public void campos(WebDataBinder binder) {
        binder.setAllowedFields("id", "nombre", "apellidos", "numeroControl", "email", "telefono");
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("inicial", usuarios.faltaAdministrador());
        return "usuarios/login";
    }

    @GetMapping({"/registro", "/configuracion-inicial", "/usuario/nuevo", "/usuario/maestro/nuevo"})
    public String nuevo(jakarta.servlet.http.HttpServletRequest request, Model model) {
        String ruta = request.getServletPath();
        if (ruta.equals("/configuracion-inicial") && !usuarios.faltaAdministrador()) return "redirect:/login";
        model.addAttribute("usuario", new Usuario());
        opciones(model, ruta);
        return ruta.equals("/registro") ? "usuarios/registro" : "usuarios/formulario";
    }

    private void opciones(Model model, String ruta) {
        boolean admin = ruta.startsWith("/usuario");
        model.addAttribute("administrando", admin);
        model.addAttribute("inicial", ruta.equals("/configuracion-inicial"));
        boolean maestro = ruta.startsWith("/usuario/maestro");
        model.addAttribute("maestro", maestro);
        model.addAttribute("destino", maestro ? "/usuario/maestro/guardar" : admin ? "/usuario/guardar" : ruta);
        if (admin) model.addAttribute("tipos", usuarios.tipos());
    }

    @GetMapping("/usuario")
    public String lista(Model model) { model.addAttribute("usuarios", usuarios.listar()); return "usuarios/lista"; }

    @GetMapping("/usuario/editar/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("usuario", usuarios.buscar(id));
        model.addAttribute("username", usuarios.cuenta(id).getUsername());
        opciones(model, "/usuario/guardar");
        return "usuarios/formulario";
    }

    @PostMapping({"/registro", "/configuracion-inicial", "/usuario/guardar", "/usuario/maestro/guardar"})
    public String guardar(@ModelAttribute("usuario") Usuario usuario, BindingResult resultado,
            @RequestParam String username, @RequestParam String password,
            @RequestParam(required=false) Long tipoId, jakarta.servlet.http.HttpServletRequest request,
            Model model, RedirectAttributes flash) {
        String ruta = request.getServletPath();
        try {
            if (resultado.hasErrors()) throw new IllegalArgumentException("Revisa los datos del formulario.");
            if (ruta.equals("/configuracion-inicial")) usuarios.crearPrimero(usuario, username, password);
            else if (ruta.equals("/registro")) usuarios.registrarEstudiante(usuario, username, password);
            else if (ruta.equals("/usuario/maestro/guardar")) usuarios.registrarMaestro(usuario, username, password);
            else usuarios.guardar(usuario, tipoId, username, password);
            flash.addFlashAttribute("mensaje", ruta.equals("/registro") ? "Cuenta de alumno creada. Inicia sesión."
                    : ruta.equals("/usuario/maestro/guardar") ? "Maestro registrado." : "Cuenta guardada.");
            return ruta.startsWith("/usuario") ? "redirect:/usuario" : "redirect:/login";
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            opciones(model, ruta);
            model.addAttribute("username", username);
            model.addAttribute("error", ex instanceof IllegalArgumentException ? ex.getMessage() : "Los datos de la cuenta ya existen.");
            return ruta.equals("/registro") ? "usuarios/registro" : "usuarios/formulario";
        }
    }

    @PostMapping("/usuario/{id}/estatus")
    public String estado(@PathVariable Long id, @RequestParam boolean activo, Principal principal, RedirectAttributes flash) {
        try { usuarios.cambiarEstatus(id, activo, principal.getName()); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/usuario";
    }

    @GetMapping("/tipo-usuario")
    public String tipos(Model model) { model.addAttribute("tipos", usuarios.tipos()); return "usuarios/tipos"; }

    @PostMapping("/tipo-usuario/guardar")
    public String guardarTipo(@RequestParam String nombre, RedirectAttributes flash) {
        try { usuarios.crearTipo(nombre); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/tipo-usuario";
    }

    @PostMapping("/tipo-usuario/{id}/estatus")
    public String tipoEstado(@PathVariable Long id, @RequestParam boolean activo, RedirectAttributes flash) {
        try { usuarios.cambiarTipo(id, activo); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/tipo-usuario";
    }
}
