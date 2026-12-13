package com.example.prueba.repositorios;

import com.example.prueba.modelos.SolicitudParticipacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SolicitudParticipacionRepository extends JpaRepository<SolicitudParticipacion, Long> {
    Optional<SolicitudParticipacion> findByEventoIdAndDocenteId(Long evento, Long docente);
    List<SolicitudParticipacion> findByDocenteIdOrderByFechaDesc(Long docente);
    List<SolicitudParticipacion> findByEventoOrganizadorUsuarioIdOrderByFechaDesc(Long organizador);
    List<SolicitudParticipacion> findAllByOrderByFechaDesc();
    boolean existsByEventoIdAndDocenteIdAndEstado(Long evento, Long docente, String estado);
}
