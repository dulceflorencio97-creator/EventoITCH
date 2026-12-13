package com.example.prueba.modelos;

import jakarta.persistence.*;

@Entity
@Table(name = "categorias")
// Representa las categorías que clasifican los eventos.
public class Categoria {
    // MySQL asigna el identificador al guardar un registro nuevo.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String nombre;
    @Column(columnDefinition = "TEXT")
    private String descripcion;
    @Column(name = "color_identificador", nullable = false, length = 7, columnDefinition = "CHAR(7)")
    private String colorIdentificador = "#2563EB";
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

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getColorIdentificador() {
        return colorIdentificador;
    }

    public void setColorIdentificador(String colorIdentificador) {
        this.colorIdentificador = colorIdentificador;
    }

    public boolean isEstatus() {
        return estatus;
    }

    public void setEstatus(boolean estatus) {
        this.estatus = estatus;
    }
}
