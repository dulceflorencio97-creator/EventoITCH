package com.example.prueba.repositorios;

import java.util.List;
import java.util.Optional;
import com.example.prueba.modelos.Espacio;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

// Consulta los espacios y permite bloquear un recinto al reservarlo.
public interface EspacioRepository extends JpaRepository<Espacio, Long> {
    List<Espacio> findByEstatusOrderByNombreAsc(boolean estatus);
    List<Espacio> findByEstatusAndNombreContainingIgnoreCaseOrderByNombreAsc(boolean estatus, String nombre);
    Optional<Espacio> findByNombre(String nombre);

    // Mantiene bloqueada la fila hasta que termine la transacción de la reserva.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Espacio e where e.id = :id")
    Optional<Espacio> bloquear(@Param("id") Long id);
}
