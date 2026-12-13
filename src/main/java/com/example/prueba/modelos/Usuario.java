package com.example.prueba.modelos;

import jakarta.persistence.*;

// Perfil del estudiante, invitado o administrador.
@Entity
@Table(name="usuarios")
public class Usuario {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=100)
    private String nombre;
    @Column(nullable=false, length=150)
    private String apellidos;
    @Column(nullable=false, unique=true, length=30)
    private String numeroControl;
    @Column(nullable=false, unique=true, length=254)
    private String email;
    @Column(length=20)
    private String telefono;
    @ManyToOne(optional=false) @JoinColumn(name="tipo_usuario_id")
    private TipoUsuario tipoUsuario;
    @Column(nullable=false)
    private boolean estatus = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public String getNumeroControl() { return numeroControl; }
    public void setNumeroControl(String numeroControl) { this.numeroControl = numeroControl; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public TipoUsuario getTipoUsuario() { return tipoUsuario; }
    public void setTipoUsuario(TipoUsuario tipoUsuario) { this.tipoUsuario = tipoUsuario; }
    public boolean isEstatus() { return estatus; }
    public void setEstatus(boolean estatus) { this.estatus = estatus; }
}

