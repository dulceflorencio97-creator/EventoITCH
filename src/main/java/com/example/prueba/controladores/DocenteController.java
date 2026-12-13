package com.example.prueba.controladores;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@Controller
@RequestMapping("/docente")
public class DocenteController {
    private final InscripcionRepository inscripciones;
    private final AsistenciaRepository asistencias;
    private final com.example.prueba.servicios.AccesoEventoService acceso;
    private final com.example.prueba.servicios.HorarioService horario;
    private final com.example.prueba.servicios.AsistenciaSesionService sesiones;
    public DocenteController(InscripcionRepository inscripciones, AsistenciaRepository asistencias, com.example.prueba.servicios.AsistenciaSesionService sesiones, com.example.prueba.servicios.AccesoEventoService acceso, com.example.prueba.servicios.HorarioService horario) {
        this.inscripciones=inscripciones; this.asistencias=asistencias; this.sesiones=sesiones; this.acceso=acceso; this.horario=horario;
    }
    // El docente consulta y registra asistencia de alumnos dentro del horario permitido.
    @GetMapping("/asistencias")
    public String buscar(@RequestParam(defaultValue="") String nombre, @RequestParam(defaultValue="") String matricula,
            @RequestParam(defaultValue="") String evento, Model model) {
        var lista=inscripciones.findAll().stream()
            .filter(i -> i.getUsuario()==null || "ESTUDIANTE".equals(i.getUsuario().getTipoUsuario().getNombre()))
            .filter(i -> contiene(i.getEstudiante(),nombre) && contiene(i.getMatricula(),matricula) && contiene(i.getEvento().getTitulo(),evento))
            .sorted(Comparator.comparing(Inscripcion::getEstudiante)).toList();
        var entradas=new HashMap<Long,Asistencia>();
        for (var i:lista) asistencias.findByInscripcionId(i.getId()).filter(Asistencia::isAsistio).ifPresent(a -> entradas.put(i.getId(),a));
        model.addAttribute("diasAsistencia",sesiones.dias(lista)); model.addAttribute("porcentajes",sesiones.porcentajes(lista)); model.addAttribute("historial",sesiones.historias(lista)); model.addAttribute("inscripciones",lista); model.addAttribute("entradas",entradas);
        var abiertas=horario.vigentes().stream().filter(horario::abierta).collect(java.util.stream.Collectors.groupingBy(a -> a.getEvento().getId()));
        var sesionesPorAlumno=new HashMap<Long,List<Agenda>>();
        for (var i:lista) sesionesPorAlumno.put(i.getId(),abiertas.getOrDefault(i.getEvento().getId(),List.of()));
        model.addAttribute("sesionesAbiertas",sesionesPorAlumno);
        model.addAttribute("nombre",nombre); model.addAttribute("matricula",matricula); model.addAttribute("evento",evento);
        return "docente/asistencias";
    }
    @PostMapping("/asistencias/{id}")
    public String registrar(@PathVariable Long id,@RequestParam Long agendaId,org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
        var inscripcion=inscripciones.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (inscripcion.getUsuario()!=null && !"ESTUDIANTE".equals(inscripcion.getUsuario().getTipoUsuario().getNombre()))
            throw new org.springframework.security.access.AccessDeniedException("El docente solo registra asistencia de alumnos.");
        try { acceso.asistirManual(inscripcion.getEvento().getId(),id,agendaId); flash.addFlashAttribute("mensaje","Asistencia del alumno registrada."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/docente/asistencias";
    }
    private boolean contiene(String dato,String filtro) { return dato.toLowerCase(Locale.ROOT).contains(filtro.strip().toLowerCase(Locale.ROOT)); }
}
