package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class AlertasClimaService {
    private final ClimaService clima;
    private final AgendaRepository agenda;
    private final PermisosEventoService permisos;
    private final ParticipacionService participacion;
    private final InscripcionRepository inscripciones;
    private final NotificacionRepository avisos;
    private final UsuarioService usuarios;
    public AlertasClimaService(ClimaService clima, AgendaRepository agenda, PermisosEventoService permisos,
            ParticipacionService participacion, InscripcionRepository inscripciones, NotificacionRepository avisos, UsuarioService usuarios) {
        this.clima=clima; this.agenda=agenda; this.permisos=permisos; this.participacion=participacion;
        this.inscripciones=inscripciones; this.avisos=avisos; this.usuarios=usuarios;
    }
    public record Alerta(Agenda sesion,String motivo) {}
    public List<Alerta> listar() {
        var pronostico=clima.consultar();
        if (pronostico.error()!=null) return List.of();
        List<Alerta> alertas=new ArrayList<>();
        for (Agenda sesion:agenda.findAll()) {
            if (!permisos.puedeVer(sesion.getEvento())) continue;
            String motivo=motivo(sesion,pronostico);
            if (!motivo.isEmpty()) alertas.add(new Alerta(sesion,motivo));
        }
        alertas.sort(Comparator.comparing(a -> a.sesion().getFecha()));
        return alertas;
    }
    private String motivo(Agenda a,ClimaService.Pronostico pronostico) {
        if (!a.isEstatus() || !"RESERVADO".equals(a.getEstadoDisponibilidad()) || !a.getEvento().isEstatus()
                || List.of("CANCELADO","FINALIZADO").contains(a.getEvento().getEstado())
                || !(a.getEvento().isEsAlAireLibre() || a.getEspacio().isEsAlAireLibre())
                || a.getFecha().isBefore(LocalDate.now()) || a.getFecha().equals(LocalDate.now()) && !a.getHoraFin().isAfter(LocalTime.now())) return "";
        return pronostico.dias().stream().filter(d -> d.fecha().equals(a.getFecha())).map(ClimaService.Dia::getAlerta).findFirst().orElse("");
    }
    // El organizador decide cuándo avisar; el sistema conserva un aviso por evento y fecha.
    @Transactional
    public void notificar(Long agendaId,String username) {
        Agenda sesion=agenda.findById(agendaId).orElseThrow(() -> new IllegalArgumentException("Sesión no encontrada."));
        permisos.comprobar(sesion.getEvento());
        var pronostico=clima.consultar();
        if (pronostico.error()!=null) throw new IllegalArgumentException("Primero actualiza el pronóstico.");
        String motivo=motivo(sesion,pronostico);
        if (motivo.isEmpty()) throw new IllegalArgumentException("No hay un aviso preventivo vigente para esta sesión.");
        Evento evento=participacion.bloquearEvento(sesion.getEvento().getId());
        String titulo="Aviso de clima: "+sesion.getFecha();
        if (avisos.existsByEventoIdAndTipoAndTitulo(evento.getId(),"CLIMA",titulo))
            throw new IllegalArgumentException("Ya se notificó el pronóstico de esta fecha.");
        String mensaje=motivo+" en Chilpancingo para "+evento.getTitulo()+". Revisa las indicaciones del organizador. Fuente: Open-Meteo; aviso preventivo.";
        for (var inscripcion:inscripciones.findByEventoIdAndEstadoNot(evento.getId(),ParticipacionService.CANCELADO))
            guardar(evento,inscripcion,null,titulo,mensaje);
        guardar(evento,null,evento.getOrganizadorUsuario()!=null ? evento.getOrganizadorUsuario() : usuarios.actual(username),titulo,mensaje);
    }
    private void guardar(Evento evento,Inscripcion inscripcion,Usuario destinatario,String titulo,String mensaje) {
        Notificacion aviso=new Notificacion(); aviso.setEvento(evento); aviso.setInscripcion(inscripcion); aviso.setDestinatario(destinatario);
        aviso.setTitulo(titulo); aviso.setMensaje(mensaje); aviso.setTipo("CLIMA"); aviso.setFechaEnvio(LocalDateTime.now()); avisos.save(aviso);
    }
}
