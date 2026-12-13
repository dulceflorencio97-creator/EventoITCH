package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="asistencias")
public class Asistencia {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional=false) @JoinColumn(unique=true, nullable=false)
    private Inscripcion inscripcion;
    @Column(nullable=false)
    private LocalDateTime fechaHoraEntrada;
    @Column(nullable=false, length=10)
    private String metodoValidacion;
    private boolean asistio;

    public Long getId() { return id; }
    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }
    public LocalDateTime getFechaHoraEntrada() { return fechaHoraEntrada; }
    public void setFechaHoraEntrada(LocalDateTime fechaHoraEntrada) { this.fechaHoraEntrada = fechaHoraEntrada; }
    public String getMetodoValidacion() { return metodoValidacion; }
    public void setMetodoValidacion(String metodoValidacion) { this.metodoValidacion = metodoValidacion; }
    public boolean isAsistio() { return asistio; }
    public void setAsistio(boolean asistio) { this.asistio = asistio; }
}
