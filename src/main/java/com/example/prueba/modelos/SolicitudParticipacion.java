package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="solicitudes_participacion", uniqueConstraints=@UniqueConstraint(columnNames={"evento_id","docente_id"}))
public class SolicitudParticipacion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional=false) private Evento evento;
    @ManyToOne(optional=false) private Usuario docente;
    private String estado = "PENDIENTE";
    private LocalDateTime fecha = LocalDateTime.now();
    public Long getId() { return id; }
    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }
    public Usuario getDocente() { return docente; }
    public void setDocente(Usuario docente) { this.docente = docente; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public LocalDateTime getFecha() { return fecha; }
}
