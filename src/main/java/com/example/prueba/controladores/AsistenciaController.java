package com.example.prueba.controladores;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

@Controller @RequestMapping("/asistencia")
public class AsistenciaController {
    private final EventoRepository eventos;
    private final InscripcionRepository inscritos;
    private final PermisosEventoService permisos;
    private final HorarioService horario;
    private final AsistenciaSesionService sesiones;
    private final AccesoEventoService acceso;
    public AsistenciaController(EventoRepository eventos,InscripcionRepository inscritos,PermisosEventoService permisos,HorarioService horario,AsistenciaSesionService sesiones,AccesoEventoService acceso) {
        this.eventos=eventos; this.inscritos=inscritos; this.permisos=permisos; this.horario=horario; this.sesiones=sesiones; this.acceso=acceso;
    }
    @GetMapping
    public String panel(@RequestParam(required=false) Long eventoId,@RequestParam(defaultValue="manual") String modo,HttpServletRequest request,Model model) {
        model.addAttribute("eventos",eventos.findAll().stream().filter(permisos::puedeVer).sorted(Comparator.comparing(Evento::getTitulo)).toList());
        model.addAttribute("modo",modo.equals("qr") ? "qr" : "manual"); model.addAttribute("eventoId",eventoId);
        if (eventoId!=null) {
            Evento evento=eventos.findById(eventoId).orElseThrow(() -> new IllegalArgumentException("Evento no encontrado.")); permisos.comprobar(evento);
            var lista=inscritos.findByEventoIdOrderByFechaInscripcionAscIdAsc(eventoId).stream().filter(i -> !request.isUserInRole("DOCENTE") || alumno(i)).toList();
            model.addAttribute("evento",evento); model.addAttribute("inscripciones",lista); model.addAttribute("dias",sesiones.dias(lista)); model.addAttribute("porcentajes",sesiones.porcentajes(lista));
            model.addAttribute("abiertas",horario.vigentes().stream().filter(a -> a.getEvento().getId().equals(eventoId)).filter(horario::abierta).toList());
        }
        return "participacion/registrar-asistencia";
    }
    @PostMapping("/manual")
    public String manual(@RequestParam Long id,@RequestParam Long agendaId,HttpServletRequest request,RedirectAttributes flash) {
        var i=inscritos.findById(id).orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada.")); comprobar(i,request);
        return registrar(i.getEvento().getId(),"manual",flash,()->acceso.asistirManual(i.getEvento().getId(),id,agendaId));
    }
    @PostMapping("/qr")
    public String qr(@RequestParam Long eventoId,@RequestParam Long agendaId,@RequestParam String token,HttpServletRequest request,RedirectAttributes flash) {
        try {
            var i=acceso.inscripcionQr(token); comprobar(i,request);
            if (!i.getEvento().getId().equals(eventoId)) throw new IllegalArgumentException("El QR pertenece a otro evento.");
            return registrar(eventoId,"qr",flash,()->acceso.asistirQr(eventoId,token,agendaId));
        } catch(IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); return "redirect:/asistencia?modo=qr&eventoId="+eventoId; }
    }
    @PostMapping("/constancia/{id}")
    public ResponseEntity<byte[]> constancia(@PathVariable Long id) {
        var i=inscritos.findById(id).orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada.")); permisos.comprobar(i.getEvento());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=constancia-"+id+".pdf").body(acceso.constancia(i.getEvento().getId(),id));
    }
    private boolean alumno(Inscripcion i) { return i.getUsuario()==null || "ESTUDIANTE".equals(i.getUsuario().getTipoUsuario().getNombre()); }
    private void comprobar(Inscripcion i,HttpServletRequest request) {
        permisos.comprobar(i.getEvento());
        if (request.isUserInRole("DOCENTE") && !alumno(i)) throw new org.springframework.security.access.AccessDeniedException("El maestro solo registra asistencia de alumnos.");
    }
    private String registrar(Long evento,String modo,RedirectAttributes flash,Runnable tarea) {
        try { tarea.run(); flash.addFlashAttribute("mensaje","Asistencia registrada. La constancia estará disponible al cumplir el mínimo requerido."); }
        catch(IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/asistencia?modo="+modo+"&eventoId="+evento;
    }
    @ExceptionHandler(IllegalArgumentException.class) public ResponseEntity<String> error(IllegalArgumentException ex) { return ResponseEntity.badRequest().body(ex.getMessage()); }
}
