package com.example.prueba.controladores;

import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.*;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/participacion/{eventoId}")
public class ParticipacionController {
    private final EventoService eventos;
    private final ParticipacionService participacion;
    private final AccesoEventoService acceso;
    private final InscripcionRepository inscripciones;
    private final AsistenciaRepository asistencias;
    private final NotificacionRepository notificaciones;
    private final UsuarioService usuarios;
    private final AlumnoService alumnos;
    private final HorarioService horario;
    private final AsistenciaSesionService sesiones;
    private final AgendaRepository agenda;

    public ParticipacionController(EventoService eventos, ParticipacionService participacion,
            AccesoEventoService acceso, InscripcionRepository inscripciones,
            AsistenciaRepository asistencias, NotificacionRepository notificaciones,
            UsuarioService usuarios, AlumnoService alumnos, HorarioService horario, AsistenciaSesionService sesiones, AgendaRepository agenda) {
        this.eventos = eventos;
        this.participacion = participacion;
        this.acceso = acceso;
        this.inscripciones = inscripciones;
        this.asistencias = asistencias;
        this.notificaciones = notificaciones;
        this.usuarios = usuarios; this.alumnos = alumnos; this.horario=horario; this.sesiones=sesiones; this.agenda=agenda;
    }

    @ModelAttribute
    public void comprobarEvento(@PathVariable Long eventoId) { eventos.buscar(eventoId); }

    @GetMapping
    public String lista(@PathVariable Long eventoId, Model model) {
        var lista = inscripciones.findByEventoIdOrderByFechaInscripcionAscIdAsc(eventoId);
        var entradas = new java.util.HashMap<Long, com.example.prueba.modelos.Asistencia>();
        for (var inscripcion : lista)
            asistencias.findByInscripcionId(inscripcion.getId())
                    .filter(com.example.prueba.modelos.Asistencia::isAsistio)
                    .ifPresent(a -> entradas.put(inscripcion.getId(), a));
        var evento=eventos.buscar(eventoId);
        long diasEvento=sesiones.diasProgramados(eventoId);
        model.addAttribute("diasEvento",diasEvento); model.addAttribute("asistenciasNecesarias",(diasEvento*evento.getPorcentajeAsistencia()+99)/100);
        model.addAttribute("evento", evento);
        var disponibles = alumnos.alumnosDisponibles(eventoId);
        model.addAttribute("alumnosDisponibles", disponibles);
        model.addAttribute("alumnosAnteriores", disponibles.stream().filter(u -> alumnos.participoAntes(u.getId(), eventoId)).map(com.example.prueba.modelos.Usuario::getId).toList());
        model.addAttribute("usuarios", usuarios.listar().stream().filter(u -> u.isEstatus()
                && java.util.List.of("ESTUDIANTE", "INVITADO", "DOCENTE").contains(u.getTipoUsuario().getNombre()) && (!Boolean.TRUE.equals(model.getAttribute("esOrganizador")) || !"ESTUDIANTE".equals(u.getTipoUsuario().getNombre()))).toList());
        model.addAttribute("inscripciones", lista); model.addAttribute("sesiones",horario.sesiones(eventoId)); model.addAttribute("sesionesHistoricas",agenda.findAll().stream().filter(a -> a.getEvento().getId().equals(eventoId)).sorted(java.util.Comparator.comparing(com.example.prueba.modelos.Agenda::getFecha)).toList()); model.addAttribute("diasAsistencia",sesiones.dias(lista)); model.addAttribute("porcentajes",sesiones.porcentajes(lista)); model.addAttribute("historial",sesiones.historias(lista));
        var abiertas=horario.vigentes().stream().filter(a -> a.getEvento().getId().equals(eventoId)).filter(horario::abierta).toList();
        model.addAttribute("sesionesAbiertas",abiertas);
        var cuentasActivas=usuarios.listar().stream().filter(u -> u.isEstatus() && u.getTipoUsuario().isEstatus()).toList();
        var vinculables=new java.util.HashMap<Long,java.util.List<com.example.prueba.modelos.Usuario>>();
        for (var i:lista) vinculables.put(i.getId(),cuentasActivas.stream().filter(u -> u.getNumeroControl().equals(i.getMatricula())).toList());
        model.addAttribute("cuentasVinculables",vinculables);
        model.addAttribute("entradas", entradas);
        model.addAttribute("avisos", notificaciones.findByInscripcionEventoIdOrderByFechaEnvioDesc(eventoId));
        return "participacion/lista";
    }

    @GetMapping("/asistencia")
    public String listaAsistencia(@PathVariable Long eventoId, Model model) {
        lista(eventoId, model);
        return "participacion/asistencia";
    }

    @PostMapping("/inscribir")
    public String inscribir(@PathVariable Long eventoId, @RequestParam String matricula,
            @RequestParam String estudiante, @RequestParam(defaultValue = "") String correo, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> participacion.inscribir(eventoId, matricula, estudiante, correo), "Registro guardado.");
    }

    @PostMapping("/editar/{id}")
    public String editar(@PathVariable Long eventoId, @PathVariable Long id, @RequestParam String estudiante, @RequestParam String correo, RedirectAttributes flash) {
        return volver(eventoId,flash,() -> participacion.editar(eventoId,id,estudiante,correo),"Inscripción actualizada.");
    }

    @PostMapping("/cancelar/{id}")
    public String cancelar(@PathVariable Long eventoId, @PathVariable Long id, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> participacion.cancelar(eventoId, id), "Inscripción cancelada.");
    }

    @PostMapping("/inscribir-usuario")
    public String inscribirUsuario(@PathVariable Long eventoId, @RequestParam Long usuarioId, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> alumnos.inscribirUsuario(eventoId, usuarios.buscar(usuarioId)), "Usuario inscrito.");
    }

    @PostMapping("/inscribir-alumnos")
    public String inscribirAlumnos(@PathVariable Long eventoId,
            @RequestParam(required=false) java.util.List<Long> alumnoIds, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> alumnos.inscribirSeleccion(eventoId, alumnoIds),
            "Alumnos registrados en el evento. Consulta su estado de inscripción o lista de espera.");
    }

    @PostMapping("/vincular/{id}")
    public String vincular(@PathVariable Long eventoId, @PathVariable Long id,
            @RequestParam Long usuarioId, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> {
            if (!participacion.buscar(id).getEvento().getId().equals(eventoId))
                throw new IllegalArgumentException("La inscripción pertenece a otro evento.");
            alumnos.vincular(id, usuarioId);
        }, "Inscripción vinculada.");
    }

    @PostMapping("/qr/{id}")
    public String qr(@PathVariable Long eventoId, @PathVariable Long id, Model model, RedirectAttributes flash) {
        try {
            model.addAttribute("pase", acceso.generarQr(eventoId, id));
            return "participacion/qr";
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/participacion/" + eventoId;
        }
    }

    @PostMapping("/asistencia/qr")
    public String entradaQr(@PathVariable Long eventoId, @RequestParam String token, @RequestParam(required=false) Long agendaId, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> acceso.asistirQr(eventoId, token,agendaId), "Asistencia por QR registrada.");
    }

    @PostMapping("/asistencia/manual/{id}")
    public String entradaManual(@PathVariable Long eventoId, @PathVariable Long id, @RequestParam(required=false) Long agendaId, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> acceso.asistirManual(eventoId, id,agendaId), "Asistencia manual registrada.");
    }

    @PostMapping("/asistencia/corregir/{id}")
    public String corregir(@PathVariable Long eventoId,@PathVariable Long id,@RequestParam Long agendaId,@RequestParam boolean presente,RedirectAttributes flash) {
        return volver(eventoId,flash,()->{
            var inscripcion=participacion.buscar(id);
            participacion.bloquearEvento(eventoId);
            if (!inscripcion.getEvento().getId().equals(eventoId)) throw new IllegalArgumentException("Inscripción de otro evento.");
            var sesion=agenda.findById(agendaId).orElseThrow(()->new IllegalArgumentException("Sesión no encontrada."));
            sesiones.corregir(inscripcion,sesion,presente);
        },"Asistencia corregida.");
    }

    @PostMapping("/constancia/{id}")
    public ResponseEntity<byte[]> constancia(@PathVariable Long eventoId, @PathVariable Long id) {
        try {
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=constancia-" + id + ".pdf")
                    .body(acceso.constancia(eventoId, id));
        } catch (IllegalArgumentException ex) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @PostMapping("/recordatorio")
    public String recordar(@PathVariable Long eventoId, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> {
            var evento = eventos.buscar(eventoId);
            participacion.comprobarEvento(evento);
            participacion.avisarEvento(eventoId, "Recordatorio del evento", "Consulta el horario de " + evento.getTitulo() + " en Agenda.");
        }, "Recordatorio registrado.");
    }

    @PostMapping("/leida/{id}")
    public String leida(@PathVariable Long eventoId, @PathVariable Long id, RedirectAttributes flash) {
        return volver(eventoId, flash, () -> participacion.marcarLeida(eventoId, id), "Notificación leída.");
    }

    private String volver(Long eventoId, RedirectAttributes flash, Runnable accion, String mensaje) {
        try {
            accion.run();
            flash.addFlashAttribute("mensaje", mensaje);
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/participacion/" + eventoId;
    }
}
