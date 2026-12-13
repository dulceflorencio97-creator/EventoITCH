package com.example.prueba.modelos;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="asistencias_sesion",uniqueConstraints=@UniqueConstraint(columnNames={"inscripcion_id","agenda_id"}))
public class AsistenciaSesion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private Inscripcion inscripcion;
    @ManyToOne(optional=false) private Agenda agenda;
    private boolean presente;
    private LocalDateTime entrada;
    private String metodo;
    public Long getId() { return id; }
    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion i) { inscripcion=i; }
    public Agenda getAgenda() { return agenda; }
    public void setAgenda(Agenda a) { agenda=a; }
    public boolean isPresente() { return presente; }
    public void setPresente(boolean p) { presente=p; }
    public LocalDateTime getEntrada() { return entrada; }
    public void setEntrada(LocalDateTime e) { entrada=e; }
    public String getMetodo() { return metodo; }
    public void setMetodo(String m) { metodo=m; }
}
