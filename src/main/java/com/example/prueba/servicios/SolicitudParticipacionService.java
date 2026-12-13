package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.*;
import java.util.List;

@Service
@Transactional
public class SolicitudParticipacionService {
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entidades;
    private final SolicitudParticipacionRepository solicitudes;
    private final UsuarioService usuarios;
    private final ParticipacionService participacion;
    private final AlumnoService alumnos;
    private final AgendaRepository agenda;
    private final NotificacionRepository avisos;
    private final InscripcionRepository inscripciones;

    public SolicitudParticipacionService(SolicitudParticipacionRepository solicitudes, UsuarioService usuarios,
            ParticipacionService participacion, AlumnoService alumnos, AgendaRepository agenda, NotificacionRepository avisos, InscripcionRepository inscripciones) {
        this.solicitudes=solicitudes; this.usuarios=usuarios; this.participacion=participacion;
        this.alumnos=alumnos; this.agenda=agenda; this.avisos=avisos; this.inscripciones=inscripciones;
    }

    public List<SolicitudParticipacion> propias(String nombre) {
        return solicitudes.findByDocenteIdOrderByFechaDesc(usuarios.actual(nombre).getId());
    }

    public List<SolicitudParticipacion> recibidas(String nombre) {
        Usuario usuario = usuarios.actual(nombre);
        if ("ADMINISTRADOR".equals(usuario.getTipoUsuario().getNombre())) return solicitudes.findAllByOrderByFechaDesc();
        if (!"ORGANIZADOR".equals(usuario.getTipoUsuario().getNombre())) throw new AccessDeniedException("Acceso denegado.");
        return solicitudes.findByEventoOrganizadorUsuarioIdOrderByFechaDesc(usuario.getId());
    }

    // El docente solicita participar; todavía no se registra una inscripción.
    public void solicitar(Long eventoId, String nombre) {
        Usuario docente = usuarios.actual(nombre);
        if (!"DOCENTE".equals(docente.getTipoUsuario().getNombre())) throw new AccessDeniedException("Solo docentes.");
        Evento evento = participacion.bloquearEvento(eventoId);
        validarEvento(evento);
        Usuario organizador = evento.getOrganizadorUsuario();
        if (organizador == null || !organizador.isEstatus() || !organizador.getTipoUsuario().isEstatus())
            throw new IllegalArgumentException("El administrador debe asignar una cuenta de organizador al evento.");
        if (solicitudes.findByEventoIdAndDocenteId(eventoId,docente.getId()).isPresent())
            throw new IllegalArgumentException("Ya enviaste una solicitud para este evento.");
        SolicitudParticipacion solicitud = new SolicitudParticipacion();
        solicitud.setEvento(evento); solicitud.setDocente(docente); solicitudes.save(solicitud);
        avisar(docente,evento,"Solicitud enviada","Tu solicitud de participación está pendiente.");
        avisar(organizador,evento,"Solicitud de participación",docente.getNombre()+" solicita participar en "+evento.getTitulo()+".");
    }

    // Solo el organizador asignado o el administrador puede resolverla una vez.
    public void resolver(Long id, boolean aprobar, String nombre) {
        SolicitudParticipacion solicitud = solicitudes.findById(id).orElseThrow(() -> new IllegalArgumentException("Solicitud no encontrada."));
        Evento evento = participacion.bloquearEvento(solicitud.getEvento().getId());
        Usuario usuario = usuarios.actual(nombre);
        if (!"ADMINISTRADOR".equals(usuario.getTipoUsuario().getNombre()) &&
                !("ORGANIZADOR".equals(usuario.getTipoUsuario().getNombre()) && evento.getOrganizadorUsuario()!=null
                && evento.getOrganizadorUsuario().getId().equals(usuario.getId()))) throw new AccessDeniedException("Este evento pertenece a otro organizador.");
        entidades.refresh(solicitud);
        if (!"PENDIENTE".equals(solicitud.getEstado())) throw new IllegalArgumentException("La solicitud ya fue resuelta.");
        if (aprobar) {
            validarEvento(evento);
            Usuario docente = solicitud.getDocente();
            if (!docente.isEstatus() || !docente.getTipoUsuario().isEstatus() || !"DOCENTE".equals(docente.getTipoUsuario().getNombre())) throw new IllegalArgumentException("El docente debe estar activo.");
            var anterior = inscripciones.findByEventoIdAndMatricula(evento.getId(),docente.getNumeroControl()).orElse(null);
            // Conserva la inscripción que el administrador ya haya registrado para el docente.
            if (anterior == null || "CANCELADO".equals(anterior.getEstado()) || anterior.getUsuario() == null || !anterior.getUsuario().getId().equals(docente.getId()))
                alumnos.inscribirUsuario(evento.getId(),docente);
        }
        solicitud.setEstado(aprobar ? "APROBADA" : "DENEGADA");
        String titulo = aprobar ? "Participación aprobada" : "Participación denegada";
        avisar(solicitud.getDocente(),evento,titulo,"Tu solicitud para "+evento.getTitulo()+" fue "+solicitud.getEstado().toLowerCase()+".");
        Usuario organizador = evento.getOrganizadorUsuario();
        avisar(organizador != null ? organizador : usuario,evento,titulo,"Se resolvió la solicitud de "+solicitud.getDocente().getNombre()+".");
    }

    private void validarEvento(Evento evento) {
        boolean vigente = agenda.findAll().stream().anyMatch(a -> a.getEvento().getId().equals(evento.getId()) && a.isEstatus()
                && "RESERVADO".equals(a.getEstadoDisponibilidad()) && (a.getFecha().isAfter(LocalDate.now())
                || a.getFecha().equals(LocalDate.now()) && a.getHoraFin().isAfter(LocalTime.now())));
        if (!evento.isEstatus() || List.of("CANCELADO","FINALIZADO").contains(evento.getEstado()) || !vigente)
            throw new IllegalArgumentException("El evento no está disponible.");
    }

    private void avisar(Usuario usuario, Evento evento, String titulo, String mensaje) {
        Notificacion aviso = new Notificacion(); aviso.setDestinatario(usuario); aviso.setEvento(evento);
        aviso.setTitulo(titulo); aviso.setMensaje(mensaje); aviso.setTipo("SISTEMA"); aviso.setFechaEnvio(LocalDateTime.now()); avisos.save(aviso);
    }
}
