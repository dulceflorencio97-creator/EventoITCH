package com.example.prueba.servicios;

import com.example.prueba.modelos.Notificacion;
import com.example.prueba.repositorios.InscripcionRepository;
import com.example.prueba.repositorios.NotificacionRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import java.time.LocalDateTime;

@Component
public class CorreoNotificaciones {
    public record Aviso(Long id, String destino, String titulo, String mensaje) {}

    private final ObjectProvider<JavaMailSender> correo;
    private final InscripcionRepository inscripciones;
    private final NotificacionRepository notificaciones;
    private final String remitente;

    public CorreoNotificaciones(ObjectProvider<JavaMailSender> correo, InscripcionRepository inscripciones,
            NotificacionRepository notificaciones, @Value("${EVENTOITCH_MAIL_FROM:}") String remitente) {
        this.correo = correo;
        this.inscripciones = inscripciones;
        this.notificaciones = notificaciones;
        this.remitente = remitente;
    }

    // El correo se intenta después de guardar la operación. Sin SMTP queda el aviso de sistema.
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enviar(Aviso aviso) {
        JavaMailSender servicio = correo.getIfAvailable();
        if (servicio == null || remitente.isBlank()) return;
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(aviso.destino());
        mensaje.setSubject(aviso.titulo());
        mensaje.setText(aviso.mensaje());
        try {
            servicio.send(mensaje);
        } catch (MailException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("No se pudo enviar el correo; se conservó el aviso de sistema.");
            return;
        }
        Notificacion registro = new Notificacion();
        registro.setInscripcion(inscripciones.getReferenceById(aviso.id()));
        registro.setTitulo(aviso.titulo());
        registro.setMensaje(aviso.mensaje());
        registro.setTipo("EMAIL");
        registro.setFechaEnvio(LocalDateTime.now());
        notificaciones.save(registro);
    }
}
