package com.example.prueba.repositorios;
import com.example.prueba.modelos.DiaHabilitado;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
public interface DiaHabilitadoRepository extends JpaRepository<DiaHabilitado,LocalDate> {}
