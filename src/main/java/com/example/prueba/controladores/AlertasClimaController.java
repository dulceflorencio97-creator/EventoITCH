package com.example.prueba.controladores;

import com.example.prueba.servicios.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.security.Principal;

@Controller
@RequestMapping("/organizador/alertas")
public class AlertasClimaController {
    private final AlertasClimaService alertas;
    private final ClimaService clima;
    public AlertasClimaController(AlertasClimaService alertas,ClimaService clima) { this.alertas=alertas; this.clima=clima; }
    @GetMapping
    public String listar(Model model) {
        model.addAttribute("clima",clima.consultar()); model.addAttribute("alertas",alertas.listar()); return "organizador/alertas";
    }
    @PostMapping("/{agendaId}")
    public String avisar(@PathVariable Long agendaId,Principal principal,RedirectAttributes flash) {
        try { alertas.notificar(agendaId,principal.getName()); flash.addFlashAttribute("mensaje","Aviso enviado al organizador y a los inscritos."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/organizador/alertas";
    }
}
