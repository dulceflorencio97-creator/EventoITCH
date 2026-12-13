package com.example.prueba.servicios;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.List;

@Service
public class HorarioService {
    private final Clock reloj;
    private final AgendaRepository agenda;
    private final DiaHabilitadoRepository dias;
    public HorarioService(Clock reloj,AgendaRepository agenda,DiaHabilitadoRepository dias) { this.reloj=reloj; this.agenda=agenda; this.dias=dias; }
    public LocalDateTime ahora() { return LocalDateTime.now(reloj); }
    public List<Agenda> sesiones(Long evento) { return agenda.findAll().stream().filter(a -> a.getEvento().getId().equals(evento) && a.isEstatus() && "RESERVADO".equals(a.getEstadoDisponibilidad())).toList(); }
    public List<Agenda> vigentes() { return agenda.findAll().stream().filter(a -> a.isEstatus() && "RESERVADO".equals(a.getEstadoDisponibilidad()) && a.getEvento().isEstatus()
        && !List.of("CANCELADO","FINALIZADO").contains(a.getEvento().getEstado()) && a.getFecha().atTime(a.getHoraFin()).isAfter(ahora()))
        .sorted(java.util.Comparator.comparing(Agenda::getFecha).thenComparing(Agenda::getHoraInicio)).toList(); }
    public void validarFecha(LocalDate fecha,LocalTime inicio) {
        if (fecha.atTime(inicio).isBefore(ahora())) throw new IllegalArgumentException("No se permiten fechas ni horas pasadas.");
        if (fecha.getDayOfWeek().getValue()>=6 && dias.findById(fecha).filter(DiaHabilitado::isActivo).isEmpty())
            throw new IllegalArgumentException("El administrador debe habilitar este sábado o domingo en Calendario.");
    }
    // El registro abre 30 minutos antes y cierra exactamente al terminar la sesión.
    public boolean abierta(Agenda sesion) {
        LocalDateTime actual=ahora();
        return sesion.getFecha().equals(actual.toLocalDate()) && !actual.isBefore(sesion.getFecha().atTime(sesion.getHoraInicio()).minusMinutes(30))
            && actual.isBefore(sesion.getFecha().atTime(sesion.getHoraFin()));
    }
    public Agenda paraAsistencia(Long evento,Long sesionId) {
        var sesiones=sesiones(evento).stream().filter(a -> sesionId==null || a.getId().equals(sesionId)).filter(this::abierta).toList();
        if (sesiones.size()!=1) throw new IllegalArgumentException("Selecciona una sesión de hoy: la asistencia abre 30 minutos antes y cierra a la hora final.");
        return sesiones.get(0);
    }
    public void comprobarInscripcion(Long evento) {
        if (vigentes().stream().noneMatch(a -> a.getEvento().getId().equals(evento))) throw new IllegalArgumentException("El evento no tiene una fecha vigente en la agenda.");
    }
    public boolean traslapan(Agenda a,Agenda b) { return a.getFecha().equals(b.getFecha()) && a.getHoraInicio().isBefore(b.getHoraFin()) && b.getHoraInicio().isBefore(a.getHoraFin()); }
}
