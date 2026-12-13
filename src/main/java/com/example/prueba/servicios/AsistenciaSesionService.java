package com.example.prueba.servicios;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service @Transactional
public class AsistenciaSesionService {
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entidades;
    private final HorarioService horario;
    private final AsistenciaSesionRepository sesiones;
    private final AsistenciaRepository resumen;
    public AsistenciaSesionService(HorarioService horario,AsistenciaSesionRepository sesiones,AsistenciaRepository resumen) { this.horario=horario; this.sesiones=sesiones; this.resumen=resumen; }
    public Map<Long,Double> porcentajes(List<Inscripcion> lista) { var mapa=new HashMap<Long,Double>(); for(var i:lista) mapa.put(i.getId(),porcentaje(i)); return mapa; }
    public Map<Long,List<AsistenciaSesion>> historias(List<Inscripcion> lista) { var mapa=new HashMap<Long,List<AsistenciaSesion>>(); for(var i:lista) mapa.put(i.getId(),historial(i.getId())); return mapa; }
    public List<AsistenciaSesion> historial(Long id) { return sesiones.findByInscripcionIdOrderByEntradaDesc(id); }
    public record Dias(long programados,long asistidos,long necesarios) {}
    public long diasProgramados(Long eventoId) { return horario.sesiones(eventoId).stream().map(Agenda::getFecha).distinct().count(); }
    public Dias resumenDias(Inscripcion inscripcion) {
        var programadas=horario.sesiones(inscripcion.getEvento().getId());
        long total=programadas.stream().map(Agenda::getFecha).distinct().count();
        // Cada fecha cuenta una vez, aunque tenga varios horarios o registros anteriores.
        long presentes=historial(inscripcion.getId()).stream().filter(AsistenciaSesion::isPresente)
            .filter(a -> programadas.stream().anyMatch(s -> s.getId().equals(a.getAgenda().getId())))
            .map(a -> a.getAgenda().getFecha()).distinct().count();
        long necesarios=(total*inscripcion.getEvento().getPorcentajeAsistencia()+99)/100;
        return new Dias(total,presentes,necesarios);
    }
    public Map<Long,Dias> dias(List<Inscripcion> lista) { var mapa=new HashMap<Long,Dias>(); for(var i:lista) mapa.put(i.getId(),resumenDias(i)); return mapa; }
    public double porcentaje(Inscripcion inscripcion) {
        var dias=resumenDias(inscripcion);
        return dias.programados()==0 ? 0 : 100.0*dias.asistidos()/dias.programados();
    }
    public void registrar(Inscripcion i,Agenda sesion,String metodo) {
        var activas=horario.sesiones(i.getEvento().getId());
        if (historial(i.getId()).stream().anyMatch(a -> a.isPresente() && a.getAgenda().getFecha().equals(sesion.getFecha()) && activas.stream().anyMatch(s -> s.getId().equals(a.getAgenda().getId())))) throw new IllegalArgumentException("La asistencia de este día ya está registrada.");
        guardar(i,sesion,true,horario.ahora(),metodo);
    }
    // La corrección histórica se ofrece únicamente en la ruta del administrador.
    public void corregir(Inscripcion i,Agenda sesion,boolean presente) {
        entidades.find(Evento.class,i.getEvento().getId(),jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (!sesion.getEvento().getId().equals(i.getEvento().getId()) || !"INSCRITO".equals(i.getEstado())) throw new IllegalArgumentException("La inscripción no corresponde a esta sesión.");
        if (sesion.getFecha().isAfter(horario.ahora().toLocalDate())) throw new IllegalArgumentException("No se corrige asistencia de días futuros.");
        guardar(i,sesion,presente,sesion.getFecha().atTime(sesion.getHoraInicio()),"CORREGIDA");
    }
    private void guardar(Inscripcion i,Agenda sesion,boolean presente,LocalDateTime entrada,String metodo) {
        var fila=sesiones.findByInscripcionIdAndAgendaId(i.getId(),sesion.getId()).orElseGet(AsistenciaSesion::new);
        fila.setInscripcion(i); fila.setAgenda(sesion); fila.setPresente(presente); fila.setEntrada(entrada); fila.setMetodo(metodo); sesiones.saveAndFlush(fila);
        // Conserva la tabla original como resumen para las pantallas existentes.
        var ultima=historial(i.getId()).stream().filter(AsistenciaSesion::isPresente).findFirst();
        var asistencia=resumen.findByInscripcionId(i.getId()).orElseGet(Asistencia::new);
        asistencia.setInscripcion(i); asistencia.setAsistio(ultima.isPresent());
        asistencia.setFechaHoraEntrada(ultima.map(AsistenciaSesion::getEntrada).orElse(entrada));
        asistencia.setMetodoValidacion(ultima.map(AsistenciaSesion::getMetodo).orElse(metodo)); resumen.save(asistencia);
    }
}
