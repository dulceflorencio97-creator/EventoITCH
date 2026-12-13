package com.example.prueba.modelos;

import jakarta.persistence.*;

// Catálogo de roles del sistema.
@Entity
@Table(name="tipos_usuario")
public class TipoUsuario {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, unique=true, length=30)
    private String nombre;
    @Column(nullable=false)
    private boolean estatus = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public boolean isEstatus() { return estatus; }
    public void setEstatus(boolean estatus) { this.estatus = estatus; }
}

