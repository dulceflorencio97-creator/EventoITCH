package com.example.prueba.controladores;

import com.example.prueba.servicios.ClimaService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ClimaController {
    private final ClimaService clima;
    public ClimaController(ClimaService clima) { this.clima=clima; }
    @GetMapping("/clima")
    public String consultar(Model model) {
        model.addAttribute("clima",clima.consultar());
        return "clima/pronostico";
    }
}
