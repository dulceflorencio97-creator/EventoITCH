package com.example.prueba.modelos;
import jakarta.persistence.*;
import java.time.LocalDate;
@Entity @Table(name="dias_habilitados")
public class DiaHabilitado {
    @Id private LocalDate fecha;
    private String motivo;
    private boolean activo=true;
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha=fecha; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo=motivo; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo=activo; }
}
