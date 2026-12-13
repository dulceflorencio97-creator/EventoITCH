package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional(readOnly=true)
public class ReporteService {
    private final EventoRepository eventos;
    private final InscripcionRepository inscripciones;
    private final AsistenciaRepository asistencias;
    private final PermisosEventoService permisos;
    private final AsistenciaSesionService sesiones;
    public ReporteService(EventoRepository eventos,InscripcionRepository inscripciones,AsistenciaRepository asistencias,PermisosEventoService permisos,AsistenciaSesionService sesiones) {
        this.eventos=eventos; this.inscripciones=inscripciones; this.asistencias=asistencias; this.permisos=permisos; this.sesiones=sesiones;
    }
    public record Fila(Inscripcion inscripcion,Asistencia asistencia,double porcentaje) {}
    public record Reporte(Evento evento,List<Fila> filas,long inscritos,long espera,long cancelados,long presentes) {}
    public List<Evento> eventos() {
        return eventos.findAll().stream().filter(permisos::puedeVer).sorted(Comparator.comparing(Evento::getTitulo)).toList();
    }
    // La misma consulta se utiliza en pantalla y en el archivo descargado.
    public Reporte consultar(Long id) {
        Evento evento=eventos.findById(id).orElseThrow(() -> new IllegalArgumentException("Evento no encontrado."));
        permisos.comprobar(evento);
        var filas=inscripciones.findByEventoIdOrderByFechaInscripcionAscIdAsc(id).stream()
            .map(i -> new Fila(i,asistencias.findByInscripcionId(i.getId()).filter(Asistencia::isAsistio).orElse(null),sesiones.porcentaje(i))).toList();
        return new Reporte(evento,filas,contar(filas,"INSCRITO"),contar(filas,"EN_LISTA_ESPERA"),contar(filas,"CANCELADO"),
            filas.stream().filter(f -> f.asistencia()!=null).count());
    }
    private long contar(List<Fila> filas,String estado) { return filas.stream().filter(f -> f.inscripcion().getEstado().equals(estado)).count(); }
    public String csv(Long id) {
        Reporte reporte=consultar(id);
        StringBuilder texto=new StringBuilder("\uFEFFEvento;Número de control o RFC;Nombre;Inscripción;Asistencia;Entrada;Porcentaje de asistencia;Mínimo requerido\r\n");
        for (Fila fila:reporte.filas()) {
            var i=fila.inscripcion(); var a=fila.asistencia();
            texto.append(celda(reporte.evento().getTitulo())).append(';').append(celda(i.getMatricula())).append(';')
                .append(celda(i.getEstudiante())).append(';').append(celda(i.getEstado())).append(';')
                .append(celda(a!=null ? "Presente" : i.getEstado().equals("INSCRITO") ? "Sin asistencia registrada" : "No aplica")).append(';')
                .append(celda(a!=null ? a.getFechaHoraEntrada().toString() : "")).append(';').append(celda(String.format(java.util.Locale.ROOT,"%.1f%%",fila.porcentaje()))).append(';').append(celda(reporte.evento().getPorcentajeAsistencia()+"%")).append("\r\n");
        }
        return texto.toString();
    }
    private String celda(String valor) {
        if (valor==null) valor="";
        // Evita que un nombre se interprete como fórmula al abrirlo en Excel.
        if (!valor.isEmpty() && "=+-@\t\r\n".indexOf(valor.charAt(0))>=0) valor="'"+valor;
        return "\""+valor.replace("\"","\"\"")+"\"";
    }
}
