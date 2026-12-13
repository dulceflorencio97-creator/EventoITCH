package com.example.prueba.servicios;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class ConflictosInscripcionService {
    private final InscripcionRepository inscripciones;
    private final UsuarioRepository usuarios;
    private final HorarioService horario;
    public ConflictosInscripcionService(InscripcionRepository inscripciones,UsuarioRepository usuarios,HorarioService horario) { this.inscripciones=inscripciones; this.usuarios=usuarios; this.horario=horario; }
    public void nueva(Long evento,String matricula) {
        horario.comprobarInscripcion(evento);
        Usuario usuario=usuarios.bloquearPorControl(matricula).orElse(null);
        for (var anterior:inscripciones.findAll()) {
            boolean misma=anterior.getMatricula().equals(matricula) || usuario!=null && anterior.getUsuario()!=null && usuario.getId().equals(anterior.getUsuario().getId());
            if (misma && !anterior.getEvento().getId().equals(evento) && vigente(anterior))
                comprobar(horario.sesiones(evento),horario.sesiones(anterior.getEvento().getId()));
        }
    }
    public void nuevaSesion(Agenda nueva) {
        var lista=inscripciones.findAll();
        for (var propia:lista) {
            if (!propia.getEvento().getId().equals(nueva.getEvento().getId()) || !vigente(propia)) continue;
            for (var otra:lista) {
                boolean misma=otra.getMatricula().equals(propia.getMatricula()) || propia.getUsuario()!=null && otra.getUsuario()!=null && propia.getUsuario().getId().equals(otra.getUsuario().getId());
                if (misma && !otra.getEvento().getId().equals(nueva.getEvento().getId()) && vigente(otra)) comprobar(List.of(nueva),horario.sesiones(otra.getEvento().getId()));
            }
        }
    }
    private boolean vigente(Inscripcion i) { return !"CANCELADO".equals(i.getEstado()) && i.getEvento().isEstatus() && !List.of("CANCELADO","FINALIZADO").contains(i.getEvento().getEstado()); }
    private void comprobar(List<Agenda> nuevas,List<Agenda> anteriores) {
        for (var a:nuevas) for (var b:anteriores) if (horario.traslapan(a,b)) throw new IllegalArgumentException("La persona ya está inscrita en otro evento con el mismo horario.");
    }
}
