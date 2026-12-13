package com.example.prueba.modelos;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="constancias")
public class Constancia {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional=false) @JoinColumn(unique=true, nullable=false)
    private Inscripcion inscripcion;
    @Column(unique=true, nullable=false, length=36)
    private String folioUnico;
    private LocalDateTime fechaEmision;
    private String plantillaUsada;
    private String urlDocumentoPdf;

    public Long getId() { return id; }
    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }
    public String getFolioUnico() { return folioUnico; }
    public void setFolioUnico(String folioUnico) { this.folioUnico = folioUnico; }
    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }
    public String getPlantillaUsada() { return plantillaUsada; }
    public void setPlantillaUsada(String plantillaUsada) { this.plantillaUsada = plantillaUsada; }
    public String getUrlDocumentoPdf() { return urlDocumentoPdf; }
    public void setUrlDocumentoPdf(String urlDocumentoPdf) { this.urlDocumentoPdf = urlDocumentoPdf; }
}
