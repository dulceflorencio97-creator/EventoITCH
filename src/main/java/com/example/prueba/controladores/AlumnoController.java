package com.example.prueba.controladores;

import com.example.prueba.servicios.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.*;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;

@Controller
@RequestMapping("/alumno")
public class AlumnoController {
    private final AlumnoService alumnos;
    private final UsuarioService usuarios;
    private final AgendaRepository agenda;
    private final AsistenciaRepository asistencias;
    private final SolicitudParticipacionService solicitudes;
    private final HorarioService horario;
    private final AsistenciaSesionService sesiones;

    public AlumnoController(AlumnoService alumnos, UsuarioService usuarios, AgendaRepository agenda,
            AsistenciaRepository asistencias, SolicitudParticipacionService solicitudes, HorarioService horario, AsistenciaSesionService sesiones) {
        this.alumnos = alumnos; this.usuarios = usuarios; this.agenda = agenda;
        this.asistencias = asistencias; this.solicitudes = solicitudes; this.horario=horario; this.sesiones=sesiones;
    }

    @GetMapping({"", "/eventos"})
    public String eventos(Principal principal, Model model) {
        model.addAttribute("usuario", usuarios.actual(principal.getName()));
        model.addAttribute("sesiones", horario.vigentes());
        return "alumno/eventos";
    }

    @GetMapping("/inscripciones")
    public String misInscripciones(Principal principal, Model model) {
        var lista = alumnos.inscripciones(principal.getName());
        var entradas = new java.util.HashMap<Long, com.example.prueba.modelos.Asistencia>();
        for (var i : lista) asistencias.findByInscripcionId(i.getId()).filter(com.example.prueba.modelos.Asistencia::isAsistio)
                .ifPresent(a -> entradas.put(i.getId(), a));
        var usuario = usuarios.actual(principal.getName());
        var permitidas = lista.stream().filter(i -> alumnos.permitido(i,usuario)).map(i -> i.getId()).toList();
        model.addAttribute("esAlumno", "ESTUDIANTE".equals(usuario.getTipoUsuario().getNombre()));
        var abiertas=horario.vigentes().stream().filter(horario::abierta).collect(java.util.stream.Collectors.groupingBy(a -> a.getEvento().getId()));
        var disponibles=new java.util.HashMap<Long,java.util.List<com.example.prueba.modelos.Agenda>>();
        var registradasHoy=new java.util.HashSet<Long>();
        for (var i:lista) {
            disponibles.put(i.getId(),abiertas.getOrDefault(i.getEvento().getId(),java.util.List.of()));
            var activas=horario.sesiones(i.getEvento().getId());
            if (sesiones.historial(i.getId()).stream().anyMatch(a -> a.isPresente() && a.getAgenda().getFecha().equals(horario.ahora().toLocalDate()) && activas.stream().anyMatch(h -> h.getId().equals(a.getAgenda().getId())))) registradasHoy.add(i.getId());
        }
        model.addAttribute("sesionesPropias",disponibles); model.addAttribute("registradasHoy",registradasHoy);
        model.addAttribute("permitidas", permitidas);
        model.addAttribute("inscripciones", lista);
        model.addAttribute("entradas", entradas); model.addAttribute("diasAsistencia",sesiones.dias(lista)); model.addAttribute("porcentajes",sesiones.porcentajes(lista)); model.addAttribute("historial",sesiones.historias(lista));
        return "alumno/inscripciones";
    }

    @GetMapping("/solicitudes")
    public String solicitudes(Principal principal, Model model) {
        if (!"DOCENTE".equals(usuarios.actual(principal.getName()).getTipoUsuario().getNombre())) throw new org.springframework.security.access.AccessDeniedException("Solo docentes.");
        model.addAttribute("solicitudes",solicitudes.propias(principal.getName()));
        return "alumno/solicitudes";
    }
    @PostMapping("/solicitar/{eventoId}")
    public String solicitar(@PathVariable Long eventoId, Principal principal, RedirectAttributes flash) {
        try { solicitudes.solicitar(eventoId,principal.getName()); flash.addFlashAttribute("mensaje","Solicitud enviada."); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error",ex.getMessage()); }
        return "redirect:/alumno/solicitudes";
    }

    @PostMapping("/inscribir/{eventoId}")
    public String inscribir(@PathVariable Long eventoId, Principal principal, RedirectAttributes flash) {
        return accion(flash, () -> alumnos.inscribir(eventoId, principal.getName()), "Inscripción guardada.");
    }

    @PostMapping("/asistencia/manual/{id}")
    public String asistenciaManual(@PathVariable Long id,@RequestParam(required=false) Long agendaId,Principal principal,RedirectAttributes flash) {
        return accion(flash,()->alumnos.asistirManual(id,agendaId,principal.getName()),"Tu asistencia manual quedó registrada.");
    }
    @PostMapping("/asistencia/qr/{id}")
    public String asistenciaQr(@PathVariable Long id,@RequestParam(required=false) Long agendaId,@RequestParam String token,Principal principal,RedirectAttributes flash) {
        return accion(flash,()->alumnos.asistirQr(id,agendaId,token,principal.getName()),"Tu asistencia por QR quedó registrada.");
    }
    @PostMapping("/cancelar/{id}")
    public String cancelar(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        return accion(flash, () -> alumnos.cancelar(id, principal.getName()), "Inscripción cancelada.");
    }

    @PostMapping("/qr/{id}")
    public String qr(@PathVariable Long id, Principal principal, Model model, RedirectAttributes flash) {
        try {
            model.addAttribute("pase", alumnos.qr(id, principal.getName()));
            model.addAttribute("registroPropio","ESTUDIANTE".equals(usuarios.actual(principal.getName()).getTipoUsuario().getNombre()));
            model.addAttribute("volver", "/alumno/inscripciones");
            return "participacion/qr";
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/alumno/inscripciones";
        }
    }

    @PostMapping("/constancia/{id}")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=constancia-" + id + ".pdf")
                .body(alumnos.constancia(id, principal.getName()));
    }

    @GetMapping("/notificaciones")
    public String avisos(Principal principal, Model model) {
        model.addAttribute("avisos", alumnos.avisos(principal.getName()));
        return "alumno/notificaciones";
    }

    @PostMapping("/notificaciones/{id}")
    public String leer(@PathVariable Long id, Principal principal) {
        alumnos.leer(id, principal.getName());
        return "redirect:/alumno/notificaciones";
    }

    private String accion(RedirectAttributes flash, Runnable ejecutar, String mensaje) {
        try { ejecutar.run(); flash.addFlashAttribute("mensaje", mensaje); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/alumno/inscripciones";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> error(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }
}
