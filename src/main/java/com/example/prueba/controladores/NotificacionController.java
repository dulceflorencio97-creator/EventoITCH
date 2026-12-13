package com.example.prueba.controladores;

import com.example.prueba.repositorios.NotificacionRepository;
import com.example.prueba.servicios.ParticipacionService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/notificaciones")
public class NotificacionController {
    private final NotificacionRepository notificaciones;
    private final ParticipacionService participacion;

    public NotificacionController(NotificacionRepository notificaciones, ParticipacionService participacion) {
        this.notificaciones = notificaciones;
        this.participacion = participacion;
    }

    // La campana muestra los avisos de todos los eventos.
    @GetMapping
    public String listar(Model model) {
        model.addAttribute("avisos", notificaciones.findAllByOrderByFechaEnvioDescIdDesc());
        return "notificaciones/lista";
    }

    @PostMapping("/leida/{id}")
    public String marcarLeida(@PathVariable Long id) {
        var aviso = notificaciones.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (aviso.getInscripcion() == null) { aviso.setLeido(true); notificaciones.save(aviso); } else participacion.marcarLeida(aviso.getInscripcion().getEvento().getId(), id);
        return "redirect:/notificaciones";
    }
}
