package com.example.prueba.controladores;
import com.example.prueba.modelos.DiaHabilitado;
import com.example.prueba.repositorios.DiaHabilitadoRepository;
import com.example.prueba.servicios.HorarioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.LocalDate;
@Controller @RequestMapping("/calendario")
public class CalendarioController {
    private final DiaHabilitadoRepository dias;
    private final HorarioService horario;
    public CalendarioController(DiaHabilitadoRepository dias,HorarioService horario) { this.dias=dias; this.horario=horario; }
    @GetMapping public String listar(Model model) { model.addAttribute("dias",dias.findAll().stream().sorted(java.util.Comparator.comparing(DiaHabilitado::getFecha)).toList()); return "calendario"; }
    @PostMapping public String guardar(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fecha,@RequestParam String motivo,@RequestParam boolean activo,RedirectAttributes flash) {
        if (fecha.isBefore(horario.ahora().toLocalDate()) || fecha.getDayOfWeek().getValue()<6 || motivo.isBlank() || motivo.length()>255) flash.addFlashAttribute("error","Selecciona un sábado o domingo vigente e indica el motivo (máximo 255 caracteres).");
        else { var dia=dias.findById(fecha).orElseGet(DiaHabilitado::new); dia.setFecha(fecha); dia.setMotivo(motivo.strip()); dia.setActivo(activo); dias.save(dia); flash.addFlashAttribute("mensaje","Calendario actualizado."); }
        return "redirect:/calendario";
    }
}
