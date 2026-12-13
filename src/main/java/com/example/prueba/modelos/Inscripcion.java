package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="inscripciones", uniqueConstraints=@UniqueConstraint(columnNames={"evento_id","matricula"}))
public class Inscripcion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="evento_id")
    private Evento evento;
    // Los registros anteriores quedan sin propietario hasta que un administrador los vincule.
    @ManyToOne @JoinColumn(name="usuario_id")
    private Usuario usuario;
    @Column(nullable=false, length=30)
    private String matricula;
    @Column(nullable=false, length=150)
    private String estudiante;
    @Column(length=254)
    private String correo;
    @Column(nullable=false)
    private LocalDateTime fechaInscripcion;
    @Column(nullable=false, length=20)
    private String estado;

    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }
    public String getMatricula() { return matricula; }
    public void setMatricula(String matricula) { this.matricula = matricula; }
    public String getEstudiante() { return estudiante; }
    public void setEstudiante(String estudiante) { this.estudiante = estudiante; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public LocalDateTime getFechaInscripcion() { return fechaInscripcion; }
    public void setFechaInscripcion(LocalDateTime fechaInscripcion) { this.fechaInscripcion = fechaInscripcion; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}
