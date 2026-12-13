package com.example.prueba.modelos;

import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.persistence.*;
import org.springframework.format.annotation.DateTimeFormat;

@Entity
@Table(name = "agenda", uniqueConstraints = @UniqueConstraint(columnNames = {"evento_id", "espacio_id", "fecha", "hora_inicio", "hora_fin"}))
// Representa la fecha y el horario reservados para un evento.
public class Agenda {
    // MySQL asigna el identificador al guardar un registro nuevo.
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // Relaciona este registro con una entidad que ya existe.
    @ManyToOne(optional = false) @JoinColumn(name = "evento_id")
    private Evento evento;
    // Relaciona este registro con una entidad que ya existe.
    @ManyToOne(optional = false) @JoinColumn(name = "espacio_id")
    private Espacio espacio;
    @Column(nullable = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;
    @Transient @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaHasta;
    public LocalDate getFechaHasta() { return fechaHasta; }
    public void setFechaHasta(LocalDate fechaHasta) { this.fechaHasta = fechaHasta; }
    @Column(nullable = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime horaInicio;
    @Column(nullable = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime horaFin;
    @Column(nullable = false, length = 15)
    private String estadoDisponibilidad = "RESERVADO";
    @Column(nullable = false)
    // true equivale a activo (1); false equivale a inactivo (0).
    private boolean estatus = true;

    // Estos métodos permiten consultar y actualizar los datos de la entidad.
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Evento getEvento() {
        return evento;
    }

    public void setEvento(Evento evento) {
        this.evento = evento;
    }

    public Espacio getEspacio() {
        return espacio;
    }

    public void setEspacio(Espacio espacio) {
        this.espacio = espacio;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(LocalTime horaInicio) {
        this.horaInicio = horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public void setHoraFin(LocalTime horaFin) {
        this.horaFin = horaFin;
    }

    public String getEstadoDisponibilidad() {
        return estadoDisponibilidad;
    }

    public void setEstadoDisponibilidad(String estadoDisponibilidad) {
        this.estadoDisponibilidad = estadoDisponibilidad;
    }

    public boolean isEstatus() {
        return estatus;
    }

    public void setEstatus(boolean estatus) {
        this.estatus = estatus;
    }
}
