package com.example.prueba.repositorios;
import com.example.prueba.modelos.AsistenciaSesion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AsistenciaSesionRepository extends JpaRepository<AsistenciaSesion,Long> {
    Optional<AsistenciaSesion> findByInscripcionIdAndAgendaId(Long inscripcion,Long agenda);
    List<AsistenciaSesion> findByInscripcionIdOrderByEntradaDesc(Long inscripcion);
}
