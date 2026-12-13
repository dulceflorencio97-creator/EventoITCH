package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="codigos_qr")
public class CodigoQr {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional=false) @JoinColumn(unique=true, nullable=false)
    private Inscripcion inscripcion;
    @Column(unique=true, nullable=false, length=64)
    private String codigoHash;
    @Column(unique=true, length=36)
    private String token;
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    private LocalDateTime fechaGeneracion;
    private LocalDateTime fechaExpiracion;
    private boolean fueUsado;

    public Long getId() { return id; }
    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }
    public String getCodigoHash() { return codigoHash; }
    public void setCodigoHash(String codigoHash) { this.codigoHash = codigoHash; }
    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public void setFechaGeneracion(LocalDateTime fechaGeneracion) { this.fechaGeneracion = fechaGeneracion; }
    public LocalDateTime getFechaExpiracion() { return fechaExpiracion; }
    public void setFechaExpiracion(LocalDateTime fechaExpiracion) { this.fechaExpiracion = fechaExpiracion; }
    public boolean isFueUsado() { return fueUsado; }
    public void setFueUsado(boolean fueUsado) { this.fueUsado = fueUsado; }
}
