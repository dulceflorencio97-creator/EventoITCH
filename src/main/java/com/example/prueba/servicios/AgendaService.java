package com.example.prueba.servicios;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
// Administra reservas y evita que un espacio se ocupe dos veces en el mismo horario.
public class AgendaService {
    private final AgendaRepository repository;
    private final EventoRepository eventos;
    private final EspacioRepository espacios;
    private final ParticipacionService participacion;
    private final PermisosEventoService permisos;
    private final HorarioService horario;
    private final ConflictosInscripcionService conflictos;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public AgendaService(AgendaRepository repository, EventoRepository eventos, EspacioRepository espacios, ParticipacionService participacion, PermisosEventoService permisos, HorarioService horario, ConflictosInscripcionService conflictos) {
        this.repository = repository; this.eventos = eventos; this.espacios = espacios;
        this.participacion = participacion; this.permisos = permisos; this.horario=horario; this.conflictos=conflictos;
    }
    // Busca el registro por su ID; devuelve un error 404 si no existe.
    public Agenda buscar(Long id) {
        Agenda reserva = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reserva no encontrada")); permisos.comprobar(reserva.getEvento()); return reserva;
    }
    // Obtiene los eventos activos para programarlos en Agenda.
    public List<Evento> eventos() { return eventos.findByEstatusOrderByTituloAsc(true).stream().filter(permisos::puedeVer).toList(); }
    public List<Espacio> espacios() { return espacios.findByEstatusOrderByNombreAsc(true); }
    // Consulta los registros que coinciden con los filtros recibidos.
    public List<Agenda> listar(boolean activo, LocalDate fecha, LocalDate desde, LocalDate hasta,
                              LocalTime hora, LocalTime inicio, LocalTime fin, String evento, String espacio) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) throw new IllegalArgumentException("La fecha inicial debe ser anterior o igual a la final.");
        if (inicio != null && fin != null && !inicio.isBefore(fin)) throw new IllegalArgumentException("La hora inicial debe ser anterior a la final.");
        return repository.buscar(activo, fecha, desde, hasta, hora, inicio, fin, evento.strip(), espacio.strip()).stream().filter(a -> permisos.puedeVer(a.getEvento())).toList();
    }
    @Transactional
    public boolean guardarRango(Agenda datos) {
        LocalDate hasta = datos.getFechaHasta() == null ? datos.getFecha() : datos.getFechaHasta();
        if (datos.getFecha() == null || hasta.isBefore(datos.getFecha()))
            throw new IllegalArgumentException("La fecha final debe ser igual o posterior a la inicial.");
        if (datos.getId() != null) {
            if (!hasta.equals(datos.getFecha())) throw new IllegalArgumentException("Edita cada sesión por separado; crea un nuevo rango para agregar días.");
            return guardar(datos);
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(datos.getFecha(), hasta) > 365)
            throw new IllegalArgumentException("El rango máximo es de un año.");
        boolean reactivada = false;
        for (LocalDate dia = datos.getFecha(); !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            Agenda sesion = new Agenda();
            sesion.setEvento(datos.getEvento()); sesion.setEspacio(datos.getEspacio()); sesion.setFecha(dia);
            sesion.setHoraInicio(datos.getHoraInicio()); sesion.setHoraFin(datos.getHoraFin());
            reactivada |= guardar(sesion);
        }
        return reactivada;
    }

    @Transactional
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public boolean guardar(Agenda datos) {
        if (datos.getEvento() == null || datos.getEvento().getId() == null) throw new IllegalArgumentException("Selecciona un evento.");
        if (datos.getFecha() == null || datos.getHoraInicio() == null || datos.getHoraFin() == null)
            throw new IllegalArgumentException("La fecha y las dos horas son obligatorias.");
        if (!datos.getHoraInicio().isBefore(datos.getHoraFin())) throw new IllegalArgumentException("La hora final debe ser posterior a la inicial.");
        Evento evento = eventos.findById(datos.getEvento().getId()).orElseThrow(() -> new IllegalArgumentException("Evento inexistente."));
        permisos.comprobar(evento);
        // El bloqueo evita que otra solicitud reserve este espacio al mismo tiempo.
        Long lugar=datos.getEspacio()!=null && datos.getEspacio().getId()!=null ? datos.getEspacio().getId() : evento.getEspacio().getId(); Espacio espacio = espacios.bloquear(lugar).orElseThrow();
        Agenda existente = repository.findByEventoIdAndEspacioIdAndFechaAndHoraInicioAndHoraFin(
            evento.getId(), espacio.getId(), datos.getFecha(), datos.getHoraInicio(), datos.getHoraFin()).orElse(null);
        Agenda reserva;
        boolean reactivada = false;
        // Si no hay ID, se registra o se recupera una fila inactiva con los mismos datos.
        if (datos.getId() == null) {
            if (existente != null && existente.isEstatus()) throw new IllegalArgumentException("Esta reserva ya existe.");
            reserva = existente == null ? new Agenda() : existente;
            reactivada = existente != null;
        } else {
            reserva = buscar(datos.getId());
            if (!reserva.isEstatus()) throw new IllegalArgumentException("Reactiva la reserva antes de editarla.");
            if (!reserva.getEvento().getId().equals(evento.getId())) throw new IllegalArgumentException("No se cambia el evento de una reserva. Desactívala y crea otra.");
            if (existente != null && !existente.getId().equals(reserva.getId())) throw new IllegalArgumentException("Ya existe otra reserva con esos datos.");
        }
        validarReserva(evento, espacio, datos.getFecha(), datos.getHoraInicio(), datos.getHoraFin(), reserva.getId());
        reserva.setEvento(evento); reserva.setEspacio(espacio); reserva.setFecha(datos.getFecha());
        reserva.setHoraInicio(datos.getHoraInicio()); reserva.setHoraFin(datos.getHoraFin());
        reserva.setEstatus(true); reserva.setEstadoDisponibilidad("RESERVADO");
        conflictos.nuevaSesion(reserva); repository.saveAndFlush(reserva);
        participacion.avisarEvento(evento.getId(), "Horario actualizado", "Consulta el horario de " + evento.getTitulo() + " en Agenda.");
        return reactivada;
    }
    // Comprueba disponibilidad, cupo y traslapes antes de confirmar la reserva.
    private void validarReserva(Evento evento, Espacio espacio, LocalDate fecha, LocalTime inicio, LocalTime fin, Long id) {
        horario.validarFecha(fecha,inicio);
        Agenda propuesta=new Agenda(); propuesta.setFecha(fecha); propuesta.setHoraInicio(inicio); propuesta.setHoraFin(fin);
        if (horario.sesiones(evento.getId()).stream().anyMatch(a -> !a.getId().equals(id) && horario.traslapan(a,propuesta))) throw new IllegalArgumentException("Las sesiones del mismo evento no pueden tener el mismo horario.");
        if (!evento.isEstatus() || !evento.getCategoria().isEstatus() || !espacio.isEstatus()) throw new IllegalArgumentException("Evento, categoría y espacio deben estar activos.");
        if (List.of("CANCELADO", "FINALIZADO").contains(evento.getEstado())) throw new IllegalArgumentException("El evento está cancelado o finalizado.");
        if (!"DISPONIBLE".equals(espacio.getEstadoOperativo())) throw new IllegalArgumentException("El espacio está en mantenimiento.");
        if (evento.getCupoMaximo() > espacio.getCapacidad()) throw new IllegalArgumentException("El cupo supera la capacidad del espacio.");
        // Hay traslape cuando ambos intervalos comparten parte del mismo horario.
        if (repository.contarConflictos(espacio.getId(), fecha, inicio, fin, id) > 0) throw new IllegalArgumentException("El espacio ya está reservado en ese horario.");
    }
    @Transactional
    // Cambia el estado activo sin borrar la fila y comprueba sus dependencias.
    public void cambiarEstatus(Long id, boolean activo) {
        Agenda reserva = buscar(id);
        // El bloqueo evita que otra solicitud reserve este espacio al mismo tiempo.
        Espacio espacio = espacios.bloquear(reserva.getEspacio().getId()).orElseThrow();
        if (activo) {

            conflictos.nuevaSesion(reserva); validarReserva(reserva.getEvento(), espacio, reserva.getFecha(), reserva.getHoraInicio(), reserva.getHoraFin(), id);
        }
        reserva.setEstatus(activo); reserva.setEstadoDisponibilidad(activo ? "RESERVADO" : "LIBERADO"); repository.save(reserva);
        participacion.avisarEvento(reserva.getEvento().getId(), activo ? "Horario disponible" : "Horario cancelado",
                "Consulta Agenda para revisar la programación actualizada.");
    }
}
