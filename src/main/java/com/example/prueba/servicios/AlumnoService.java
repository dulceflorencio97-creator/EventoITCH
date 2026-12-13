package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;

@Service
@Transactional
public class AlumnoService {
    private final UsuarioService usuarios;
    private final ParticipacionService participacion;
    private final InscripcionRepository inscripciones;
    private final NotificacionRepository avisos;
    private final AccesoEventoService acceso;
    private final SolicitudParticipacionRepository solicitudes;

    public AlumnoService(UsuarioService usuarios, ParticipacionService participacion, InscripcionRepository inscripciones,
            NotificacionRepository avisos, AccesoEventoService acceso, SolicitudParticipacionRepository solicitudes) {
        this.usuarios = usuarios; this.participacion = participacion; this.inscripciones = inscripciones;
        this.avisos = avisos; this.acceso = acceso; this.solicitudes = solicitudes;
    }

    public List<Inscripcion> inscripciones(String nombre) {
        return inscripciones.findByUsuarioIdOrderByFechaInscripcionDesc(usuarios.actual(nombre).getId());
    }
    public List<Notificacion> avisos(String nombre) {
        Usuario usuario = usuarios.actual(nombre);
        return avisos.personales(usuario.getId()).stream().filter(n -> n.getInscripcion() == null || permitido(n.getInscripcion(),usuario)).toList();
    }

    // El identificador de la cuenta viene de la sesión, nunca de un campo del formulario.
    public void inscribir(Long evento, String nombre) {
        Usuario usuario = usuarios.actual(nombre);
        if (!"ESTUDIANTE".equals(usuario.getTipoUsuario().getNombre()))
            throw new AccessDeniedException("Un invitado debe ser inscrito por el administrador.");
        inscribirUsuario(evento, usuario);
    }

    public void inscribirUsuario(Long evento, Usuario usuario) {
        var sesion=org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean organizador=sesion!=null && sesion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ORGANIZADOR"));
        if (organizador && !List.of("INVITADO","DOCENTE").contains(usuario.getTipoUsuario().getNombre())) throw new AccessDeniedException("El alumno se inscribe desde su propia cuenta. El organizador inscribe invitados y docentes.");
        inscribirCuenta(evento, usuario);
    }

    public List<Usuario> alumnosDisponibles(Long evento) {
        var registrados = inscripciones.findByEventoIdOrderByFechaInscripcionAscIdAsc(evento);
        return usuarios.listar().stream().filter(u -> u.isEstatus() && u.getTipoUsuario().isEstatus()
            && "ESTUDIANTE".equals(u.getTipoUsuario().getNombre()))
            .filter(u -> registrados.stream().noneMatch(i -> i.getMatricula().equals(u.getNumeroControl())
                && !"CANCELADO".equals(i.getEstado()))).toList();
    }

    public boolean participoAntes(Long usuarioId, Long evento) {
        return inscripciones.findByUsuarioIdOrderByFechaInscripcionDesc(usuarioId).stream()
            .anyMatch(i -> !i.getEvento().getId().equals(evento) && !"CANCELADO".equals(i.getEstado()));
    }

    public void inscribirSeleccion(Long evento, List<Long> seleccion) {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream().noneMatch(a -> List.of("ROLE_ADMINISTRADOR", "ROLE_ORGANIZADOR").contains(a.getAuthority())))
            throw new AccessDeniedException("Solo administración u organizadores pueden seleccionar alumnos.");
        var ids = seleccion == null ? List.<Long>of() : seleccion.stream().distinct().toList();
        if (ids.isEmpty() || ids.size() > 200) throw new IllegalArgumentException("Selecciona entre 1 y 200 alumnos.");
        var disponibles = alumnosDisponibles(evento).stream().map(Usuario::getId).toList();
        if (!disponibles.containsAll(ids)) throw new IllegalArgumentException("Algún alumno ya está inscrito, está inactivo o no es una cuenta de alumno. Actualiza la lista.");
        for (Long id : ids) inscribirCuenta(evento, usuarios.buscar(id));
    }

    private void inscribirCuenta(Long evento, Usuario usuario) {
        if (!usuario.isEstatus() || !usuario.getTipoUsuario().isEstatus())
            throw new IllegalArgumentException("Usuario inactivo.");
        if (!List.of("ESTUDIANTE", "INVITADO", "DOCENTE").contains(usuario.getTipoUsuario().getNombre()))
            throw new IllegalArgumentException("Selecciona un estudiante, invitado o docente.");
        Inscripcion anterior = inscripciones.findByEventoIdAndMatricula(evento, usuario.getNumeroControl()).orElse(null);
        if (anterior != null && anterior.getUsuario() != null && !anterior.getUsuario().getId().equals(usuario.getId()))
            throw new IllegalArgumentException("La inscripción pertenece a otra cuenta.");
        Inscripcion nueva = participacion.inscribir(evento, usuario.getNumeroControl(),
                usuario.getNombre() + " " + usuario.getApellidos(), usuario.getEmail());
        nueva.setUsuario(usuario);
    }

    public Inscripcion propia(Long id, String nombre) {
        Inscripcion inscripcion = participacion.buscar(id);
        if (inscripcion.getUsuario() == null || !inscripcion.getUsuario().getId().equals(usuarios.actual(nombre).getId()))
            throw new AccessDeniedException("La inscripción pertenece a otra persona.");
        return inscripcion;
    }

    // Cada alumno registra únicamente su propia asistencia; el horario se valida en el servicio de acceso.
    public void asistirManual(Long id,Long agendaId,String nombre) {
        var propia=paraAsistencia(id,nombre);
        acceso.asistirManual(propia.getEvento().getId(),id,agendaId);
    }
    public void asistirQr(Long id,Long agendaId,String token,String nombre) {
        var propia=paraAsistencia(id,nombre);
        var delQr=acceso.inscripcionQr(token);
        if (!delQr.getId().equals(propia.getId())) throw new AccessDeniedException("El QR no pertenece a tu inscripción.");
        acceso.asistirQr(propia.getEvento().getId(),token,agendaId);
    }
    private Inscripcion paraAsistencia(Long id,String nombre) {
        if (!"ESTUDIANTE".equals(usuarios.actual(nombre).getTipoUsuario().getNombre()))
            throw new AccessDeniedException("Este registro de asistencia es exclusivo para alumnos.");
        return propia(id,nombre);
    }
    public void cancelar(Long id, String nombre) {
        var propia = propia(id, nombre);
        participacion.cancelar(propia.getEvento().getId(), id);
    }
    public AccesoEventoService.Pase qr(Long id, String nombre) {
        var propia = propia(id, nombre);
        exigirParticipacion(propia,nombre);
        return acceso.generarQr(propia.getEvento().getId(), id);
    }
    public byte[] constancia(Long id, String nombre) {
        var propia = propia(id, nombre);
        exigirParticipacion(propia,nombre);
        return acceso.constancia(propia.getEvento().getId(), id);
    }
    public void leer(Long id, String nombre) {
        var aviso = avisos.findById(id).orElseThrow(() -> new IllegalArgumentException("Aviso no encontrado."));
        if (aviso.getDestinatario() != null) {
            if (!aviso.getDestinatario().getId().equals(usuarios.actual(nombre).getId())) throw new AccessDeniedException("Aviso de otra persona.");
            aviso.setLeido(true); return;
        }
        var inscripcion = propia(aviso.getInscripcion().getId(), nombre);
        exigirParticipacion(inscripcion,nombre);
        participacion.marcarLeida(aviso.getInscripcion().getEvento().getId(), id);
    }

    public boolean permitido(Inscripcion inscripcion, Usuario usuario) {
        return !"DOCENTE".equals(usuario.getTipoUsuario().getNombre()) || solicitudes.existsByEventoIdAndDocenteIdAndEstado(inscripcion.getEvento().getId(),usuario.getId(),"APROBADA");
    }
    private void exigirParticipacion(Inscripcion inscripcion, String nombre) {
        if (!permitido(inscripcion,usuarios.actual(nombre))) throw new AccessDeniedException("Tu participación requiere aprobación del organizador.");
    }

    // Solo el administrador usa esta operación para asignar los registros anteriores.
    public void vincular(Long id, Long usuarioId) {
        var inscripcion = participacion.buscar(id);
        Usuario usuario = usuarios.buscar(usuarioId);
        if (!usuario.getNumeroControl().equals(inscripcion.getMatricula()))
            throw new IllegalArgumentException("La matrícula del usuario debe coincidir con la inscripción.");
        inscripcion.setUsuario(usuario);
    }
}
