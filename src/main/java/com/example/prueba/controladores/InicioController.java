package com.example.prueba.controladores;
import com.example.prueba.servicios.HorarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
public class InicioController {
    private final HorarioService horario;
    public InicioController(HorarioService horario) { this.horario=horario; }
    @GetMapping({"/","/inicio"}) public String inicio(Model model) { model.addAttribute("sesiones",horario.vigentes()); return "inicio"; }
}
