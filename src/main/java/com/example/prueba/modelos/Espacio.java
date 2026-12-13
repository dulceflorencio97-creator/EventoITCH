package com.example.prueba.modelos;

import jakarta.persistence.*;

@Entity
@Table(name = "espacios")
// Representa un lugar del instituto y guarda su foto, capacidad y disponibilidad.
public class Espacio {
    // MySQL asigna el identificador al guardar un registro nuevo.
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 150)
    private String nombre;
    // Guarda el contenido de la foto dentro de la base de datos.
    @Lob
    @Column(name = "foto", columnDefinition = "LONGBLOB")
    private byte[] fotoLugar;
    @Column(nullable = false, length = 20)
    private String tipo = "AULA";
    @Column(nullable = false)
    private Integer capacidad;
    @Column(nullable = false)
    private boolean esAlAireLibre;
    @Column(nullable = false, length = 255)
    private String ubicacionFisica;
    @Column(nullable = false, length = 20)
    private String estadoOperativo = "DISPONIBLE";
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

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public byte[] getFotoLugar() {
        return fotoLugar;
    }

    public void setFotoLugar(byte[] fotoLugar) {
        this.fotoLugar = fotoLugar;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public Integer getCapacidad() {
        return capacidad;
    }

    public void setCapacidad(Integer capacidad) {
        this.capacidad = capacidad;
    }

    public boolean isEsAlAireLibre() {
        return esAlAireLibre;
    }

    public void setEsAlAireLibre(boolean esAlAireLibre) {
        this.esAlAireLibre = esAlAireLibre;
    }

    public String getUbicacionFisica() {
        return ubicacionFisica;
    }

    public void setUbicacionFisica(String ubicacionFisica) {
        this.ubicacionFisica = ubicacionFisica;
    }

    public String getEstadoOperativo() {
        return estadoOperativo;
    }

    public void setEstadoOperativo(String estadoOperativo) {
        this.estadoOperativo = estadoOperativo;
    }

    public boolean isEstatus() {
        return estatus;
    }

    public void setEstatus(boolean estatus) {
        this.estatus = estatus;
    }
}
