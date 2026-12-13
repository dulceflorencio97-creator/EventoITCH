package com.example.prueba.repositorios;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import com.example.prueba.modelos.Agenda;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

// Consulta las reservas y los horarios ocupados de cada espacio.
public interface AgendaRepository extends JpaRepository<Agenda, Long> {
    boolean existsByEventoIdAndEstatusTrue(Long eventoId);
    boolean existsByEspacioIdAndEstatusTrue(Long espacioId);
    Optional<Agenda> findByEventoIdAndEspacioIdAndFechaAndHoraInicioAndHoraFin(
        Long eventoId, Long espacioId, LocalDate fecha, LocalTime inicio, LocalTime fin);

    // Cuenta reservas activas del mismo espacio y fecha que se cruzan con el horario solicitado.
    // Se excluye el propio registro cuando se está editando.
    @Query("""
        select count(a) from Agenda a where a.estatus = true
        and a.estadoDisponibilidad = 'RESERVADO' and a.espacio.id = :espacio
        and a.fecha = :fecha and a.horaInicio < :fin and a.horaFin > :inicio
        and (:id is null or a.id <> :id)
        """)
    long contarConflictos(@Param("espacio") Long espacio, @Param("fecha") LocalDate fecha,
                         @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin, @Param("id") Long id);

    // Combina filtros opcionales de fechas, horas, evento y espacio; los nulos se omiten.
    @Query("""
        select a from Agenda a where a.estatus = :activo
        and (:fecha is null or a.fecha = :fecha)
        and (:desde is null or a.fecha >= :desde) and (:hasta is null or a.fecha <= :hasta)
        and (:hora is null or (a.horaInicio <= :hora and a.horaFin > :hora))
        and (:inicio is null or a.horaFin > :inicio) and (:fin is null or a.horaInicio < :fin)
        and lower(a.evento.titulo) like lower(concat('%', :evento, '%'))
        and lower(a.espacio.nombre) like lower(concat('%', :espacio, '%'))
        order by a.fecha, a.horaInicio
        """)
    List<Agenda> buscar(@Param("activo") boolean activo, @Param("fecha") LocalDate fecha,
        @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta, @Param("hora") LocalTime hora,
        @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin,
        @Param("evento") String evento, @Param("espacio") String espacio);
}
