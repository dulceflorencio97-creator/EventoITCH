package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="notificaciones")
public class Notificacion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne
    private Inscripcion inscripcion;
    @ManyToOne private Usuario destinatario;
    @ManyToOne private Evento evento;
    public Usuario getDestinatario() { return destinatario; }
    public void setDestinatario(Usuario usuario) { destinatario = usuario; }
    public Evento getEvento() { return evento != null ? evento : inscripcion.getEvento(); }
    public void setEvento(Evento evento) { this.evento = evento; }
    @Column(nullable=false)
    private String titulo;
    @Column(nullable=false, length=1000)
    private String mensaje;
    private String tipo;
    private LocalDateTime fechaEnvio;
    private boolean leido;

    public Long getId() { return id; }
    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public LocalDateTime getFechaEnvio() { return fechaEnvio; }
    public void setFechaEnvio(LocalDateTime fechaEnvio) { this.fechaEnvio = fechaEnvio; }
    public boolean isLeido() { return leido; }
    public void setLeido(boolean leido) { this.leido = leido; }
}
