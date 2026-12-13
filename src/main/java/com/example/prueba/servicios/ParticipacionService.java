package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class ParticipacionService {
    public static final String INSCRITO = "INSCRITO";
    public static final String ESPERA = "EN_LISTA_ESPERA";
    public static final String CANCELADO = "CANCELADO";

    private final EventoRepository eventos;
    private final InscripcionRepository inscripciones;
    private final AsistenciaRepository asistencias;
    private final NotificacionRepository notificaciones;
    private final CodigoQrRepository codigos;
    private final ApplicationEventPublisher publicador;
    private final ConflictosInscripcionService conflictos;
    // Mismo reloj que el resto del sistema (zona horaria de México).
    private final java.time.Clock reloj;

    public ParticipacionService(EventoRepository eventos, InscripcionRepository inscripciones,
            AsistenciaRepository asistencias, NotificacionRepository notificaciones, CodigoQrRepository codigos,
            ApplicationEventPublisher publicador, ConflictosInscripcionService conflictos, java.time.Clock reloj) {
        this.reloj = reloj;
        this.eventos = eventos;
        this.inscripciones = inscripciones;
        this.asistencias = asistencias;
        this.notificaciones = notificaciones;
        this.codigos = codigos;
        this.publicador = publicador; this.conflictos=conflictos;
    }

    public Evento bloquearEvento(Long id) {
        return eventos.bloquear(id).orElseThrow(() -> new IllegalArgumentException("Evento no encontrado."));
    }

    public Inscripcion buscar(Long id) {
        return inscripciones.findById(id).orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada."));
    }

    public void comprobarEvento(Evento evento) {
        if (!evento.isEstatus() || List.of("FINALIZADO", "CANCELADO").contains(evento.getEstado()))
            throw new IllegalArgumentException("El evento no está disponible.");
    }

    // El bloqueo hace que dos inscripciones no puedan tomar el último lugar.
    public Inscripcion inscribir(Long eventoId, String matricula, String estudiante, String correo) {
        Evento evento = bloquearEvento(eventoId);
        comprobarEvento(evento);
        matricula = matricula.strip().toUpperCase(java.util.Locale.ROOT);
        estudiante = estudiante.strip();
        correo = correo.strip();
        if (matricula.isBlank() || matricula.length() > 30 || estudiante.isBlank() || estudiante.length() > 150)
            throw new IllegalArgumentException("Escribe una matrícula y un nombre válidos.");
        if (!correo.isEmpty() && (correo.length() > 254 || !correo.matches("[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+")))
            throw new IllegalArgumentException("Escribe un correo válido.");
        conflictos.nueva(eventoId,matricula);
        Inscripcion inscripcion = inscripciones.findByEventoIdAndMatricula(eventoId, matricula).orElseGet(Inscripcion::new);
        if (inscripcion.getId() != null && !CANCELADO.equals(inscripcion.getEstado()))
            throw new IllegalArgumentException("La matrícula ya está registrada en el evento.");
        inscripcion.setEvento(evento);
        inscripcion.setMatricula(matricula);
        inscripcion.setEstudiante(estudiante);
        inscripcion.setCorreo(correo);
        
        inscripcion.setFechaInscripcion(LocalDateTime.now(reloj));
        boolean hayCupo = inscripciones.countByEventoIdAndEstado(eventoId, INSCRITO) < evento.getCupoMaximo();
        inscripcion.setEstado(hayCupo ? INSCRITO : ESPERA);
        inscripciones.save(inscripcion);
        
        avisar(inscripcion, "Inscripción", hayCupo ? "Tu lugar está confirmado." : "Estás en la lista de espera.");
        return inscripcion;
    }

    // Actualiza los datos de la inscripción conservando su matrícula, lugar y asistencia.
    public void editar(Long eventoId, Long id, String estudiante, String correo) {
        bloquearEvento(eventoId);
        Inscripcion inscripcion = buscar(id);
        if (!inscripcion.getEvento().getId().equals(eventoId)) throw new IllegalArgumentException("La inscripción pertenece a otro evento.");
        estudiante = estudiante.strip(); correo = correo.strip();
        if (estudiante.isBlank() || estudiante.length()>150) throw new IllegalArgumentException("Escribe un nombre válido.");
        if (!correo.isEmpty() && (correo.length()>254 || !correo.matches("[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+"))) throw new IllegalArgumentException("Correo inválido.");
        inscripcion.setEstudiante(estudiante); inscripcion.setCorreo(correo);
    }

    public void cancelar(Long eventoId, Long id) {
        Evento evento = bloquearEvento(eventoId);
        Inscripcion inscripcion = buscar(id);
        
        if (!inscripcion.getEvento().getId().equals(eventoId))
            throw new IllegalArgumentException("La inscripción no pertenece al evento.");
        if (CANCELADO.equals(inscripcion.getEstado())) return;
        if (asistencias.findByInscripcionId(id).filter(Asistencia::isAsistio).isPresent())
            throw new IllegalArgumentException("No se puede cancelar una inscripción con asistencia registrada.");
        boolean teniaLugar = INSCRITO.equals(inscripcion.getEstado());
        inscripcion.setEstado(CANCELADO);
        codigos.findByInscripcionId(id).ifPresent(qr -> qr.setFueUsado(true));
        avisar(inscripcion, "Inscripción cancelada", "Se canceló tu registro.");
        
        if (teniaLugar && evento.isEstatus() && !List.of("CANCELADO", "FINALIZADO").contains(evento.getEstado()))
            promover(evento);
    }

    // La fecha de inscripción y el ID conservan el orden de llegada.
    public void promover(Evento evento) {
        long libres = evento.getCupoMaximo() - inscripciones.countByEventoIdAndEstado(evento.getId(), INSCRITO);
        for (long i = 0; i < libres; i++) {
            Inscripcion siguiente = inscripciones.findFirstByEventoIdAndEstadoOrderByFechaInscripcionAscIdAsc(
                    evento.getId(), ESPERA).orElse(null);
            if (siguiente == null) break;
            siguiente.setEstado(INSCRITO);
            avisar(siguiente, "Lugar disponible", "Se liberó un asiento en «" + evento.getTitulo()
                    + "». Eras la primera persona en la lista de espera y tu inscripción ya está confirmada.");
        }
    }

    public void avisarEvento(Long eventoId, String titulo, String mensaje) {
        for (Inscripcion inscripcion : inscripciones.findByEventoIdAndEstadoNot(eventoId, CANCELADO))
            avisar(inscripcion, titulo, mensaje);
    }

    private void avisar(Inscripcion inscripcion, String titulo, String mensaje) {
        Notificacion aviso = new Notificacion();
        aviso.setInscripcion(inscripcion);
        aviso.setTitulo(titulo);
        aviso.setMensaje(mensaje);
        aviso.setTipo("SISTEMA");
        aviso.setFechaEnvio(LocalDateTime.now());
        notificaciones.save(aviso);
        if (inscripcion.getCorreo() != null && !inscripcion.getCorreo().isBlank())
            publicador.publishEvent(new CorreoNotificaciones.Aviso(inscripcion.getId(), inscripcion.getCorreo(), titulo, mensaje));
    }

    public void marcarLeida(Long eventoId, Long id) {
        Notificacion aviso = notificaciones.findById(id).orElseThrow(() -> new IllegalArgumentException("Aviso no encontrado."));
        if (!aviso.getInscripcion().getEvento().getId().equals(eventoId))
            throw new IllegalArgumentException("El aviso no pertenece al evento.");
        aviso.setLeido(true);
    }
}
