package com.example.prueba.configuracion;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.HorarioService;
import org.springframework.stereotype.Component;
import org.springframework.boot.*;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AsistenciasAnteriores implements ApplicationRunner {
    private final AsistenciaRepository anteriores;
    private final AsistenciaSesionRepository sesiones;
    private final AgendaRepository agenda;
    public AsistenciasAnteriores(AsistenciaRepository anteriores,AsistenciaSesionRepository sesiones,AgendaRepository agenda) { this.anteriores=anteriores; this.sesiones=sesiones; this.agenda=agenda; }
    // Vincula registros anteriores solo cuando su fecha y hora corresponden a una sesión única.
    @Override @Transactional public void run(ApplicationArguments args) {
        for (var anterior:anteriores.findAll()) {
            if (!anterior.isAsistio() || !sesiones.findByInscripcionIdOrderByEntradaDesc(anterior.getInscripcion().getId()).isEmpty()) continue;
            var opciones=agenda.findAll().stream().filter(a -> a.getEvento().getId().equals(anterior.getInscripcion().getEvento().getId())).filter(a -> a.getFecha().equals(anterior.getFechaHoraEntrada().toLocalDate())
                && !anterior.getFechaHoraEntrada().isBefore(a.getFecha().atTime(a.getHoraInicio()).minusMinutes(30))
                && anterior.getFechaHoraEntrada().isBefore(a.getFecha().atTime(a.getHoraFin()))).toList();
            if (opciones.size()!=1) continue;
            var fila=new AsistenciaSesion(); fila.setAgenda(opciones.get(0)); fila.setInscripcion(anterior.getInscripcion()); fila.setPresente(true);
            fila.setEntrada(anterior.getFechaHoraEntrada()); fila.setMetodo(anterior.getMetodoValidacion()); sesiones.save(fila);
        }
    }
}
