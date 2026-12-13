package com.example.prueba.controladores;

import com.example.prueba.servicios.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;

@Controller
@RequestMapping("/organizador")
public class OrganizadorController {
    private final SolicitudParticipacionService solicitudes;
    private final AlumnoService alumnos;
    public OrganizadorController(SolicitudParticipacionService solicitudes, AlumnoService alumnos) {
        this.solicitudes=solicitudes; this.alumnos=alumnos;
    }
    @GetMapping("/solicitudes")
    public String listar(Principal principal, Model model) {
        model.addAttribute("solicitudes",solicitudes.recibidas(principal.getName()));
        return "organizador/solicitudes";
    }
    @PostMapping("/solicitudes/{id}")
    public String resolver(@PathVariable Long id, @RequestParam boolean aprobar, Principal principal, RedirectAttributes flash) {
        try { solicitudes.resolver(id,aprobar,principal.getName()); flash.addFlashAttribute("mensaje",aprobar ? "Participación aprobada." : "Participación denegada."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/organizador/solicitudes";
    }
    @GetMapping("/notificaciones")
    public String avisos(Principal principal, Model model) {
        model.addAttribute("avisos",alumnos.avisos(principal.getName()));
        model.addAttribute("rutaAvisos","/organizador/notificaciones/");
        return "alumno/notificaciones";
    }
    @PostMapping("/notificaciones/{id}")
    public String leer(@PathVariable Long id, Principal principal) {
        alumnos.leer(id,principal.getName());
        return "redirect:/organizador/notificaciones";
    }
}
