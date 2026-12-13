package com.example.prueba.modelos;

import jakarta.persistence.*;

@Entity
@Table(name = "eventos", uniqueConstraints = @UniqueConstraint(name = "uk_eventos_titulo", columnNames = {"titulo"}))
// Guarda la información del evento y sus relaciones con categoría y espacio.
public class Evento {
    // MySQL asigna el identificador al guardar un registro nuevo.
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 200)
    private String titulo;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String descripcion;
    // Relaciona este registro con una entidad que ya existe.
    @ManyToOne(optional = false) @JoinColumn(name = "categoria_id")
    private Categoria categoria;
    // Relaciona este registro con una entidad que ya existe.
    @ManyToOne(optional = false) @JoinColumn(name = "espacio_id")
    private Espacio espacio;

    @Column(nullable = false, length = 150)
    private String organizador;
    @ManyToOne @JoinColumn(name="organizador_usuario_id")
    private Usuario organizadorUsuario;
    public Usuario getOrganizadorUsuario() { return organizadorUsuario; }
    public void setOrganizadorUsuario(Usuario usuario) { this.organizadorUsuario = usuario; }
    @Column(nullable = false)
    private Integer cupoMaximo;
    @Column(nullable=false, columnDefinition="integer default 100")
    private Integer porcentajeAsistencia=100;
    public Integer getPorcentajeAsistencia() { return porcentajeAsistencia; }
    public void setPorcentajeAsistencia(Integer porcentaje) { porcentajeAsistencia=porcentaje; }
    @Column(nullable = false)
    private boolean esAlAireLibre;
    @Column(nullable = false, length = 30)
    private String estado = "PROGRAMADO";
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

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public void setCategoria(Categoria categoria) {
        this.categoria = categoria;
    }

    public Espacio getEspacio() {
        return espacio;
    }

    public void setEspacio(Espacio espacio) {
        this.espacio = espacio;
    }

    public String getOrganizador() {
        return organizador;
    }

    public void setOrganizador(String organizador) {
        this.organizador = organizador;
    }

    public Integer getCupoMaximo() {
        return cupoMaximo;
    }

    public void setCupoMaximo(Integer cupoMaximo) {
        this.cupoMaximo = cupoMaximo;
    }

    public boolean isEsAlAireLibre() {
        return esAlAireLibre;
    }

    public void setEsAlAireLibre(boolean esAlAireLibre) {
        this.esAlAireLibre = esAlAireLibre;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public boolean isEstatus() {
        return estatus;
    }

    public void setEstatus(boolean estatus) {
        this.estatus = estatus;
    }
}
