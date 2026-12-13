package com.example.prueba.modelos;

import jakarta.persistence.*;

// Credenciales separadas del perfil; la contraseña se guarda como hash BCrypt.
@Entity
@Table(name="autenticacion")
public class Autenticacion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional=false) @JoinColumn(name="usuario_id", nullable=false, unique=true)
    private Usuario usuario;
    @Column(nullable=false, unique=true, length=80)
    private String username;
    @Column(nullable=false, length=100)
    private String passwordHash;
    
    private java.time.LocalDateTime ultimoAcceso;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public java.time.LocalDateTime getUltimoAcceso() { return ultimoAcceso; }
    public void setUltimoAcceso(java.time.LocalDateTime ultimoAcceso) { this.ultimoAcceso = ultimoAcceso; }
}

