package com.example.prueba.repositorios;

import com.example.prueba.modelos.Constancia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface ConstanciaRepository extends JpaRepository<Constancia, Long> {
    Optional<Constancia> findByInscripcionId(Long inscripcionId);
}
