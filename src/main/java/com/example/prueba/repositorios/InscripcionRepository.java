package com.example.prueba.repositorios;

import com.example.prueba.modelos.Inscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long> {
    List<Inscripcion> findByUsuarioIdOrderByFechaInscripcionDesc(Long usuarioId);
    Optional<Inscripcion> findByEventoIdAndMatricula(Long eventoId, String matricula);
    long countByEventoIdAndEstado(Long eventoId, String estado);
    Optional<Inscripcion> findFirstByEventoIdAndEstadoOrderByFechaInscripcionAscIdAsc(Long eventoId, String estado);
    List<Inscripcion> findByEventoIdOrderByFechaInscripcionAscIdAsc(Long eventoId);
    List<Inscripcion> findByEventoIdAndEstadoNot(Long eventoId, String estado);
}
