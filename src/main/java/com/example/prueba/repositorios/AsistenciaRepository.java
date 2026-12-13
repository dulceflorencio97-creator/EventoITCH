package com.example.prueba.repositorios;

import com.example.prueba.modelos.Asistencia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface AsistenciaRepository extends JpaRepository<Asistencia, Long> {
    Optional<Asistencia> findByInscripcionId(Long inscripcionId);
}
