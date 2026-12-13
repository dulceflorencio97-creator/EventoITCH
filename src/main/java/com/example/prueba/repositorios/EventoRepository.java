package com.example.prueba.repositorios;

import java.util.List;
import java.util.Optional;
import com.example.prueba.modelos.Evento;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

// Consulta eventos y comprueba sus relaciones con categorías y espacios.
public interface EventoRepository extends JpaRepository<Evento, Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Evento e where e.id = :id")
    Optional<Evento> bloquear(@Param("id") Long id);

    List<Evento> findByEstatusOrderByTituloAsc(boolean estatus);
    Optional<Evento> findByTituloAndEspacioId(String titulo, Long espacioId);
    boolean existsByTituloIgnoreCaseAndIdNot(String titulo, Long id);
    boolean existsByCategoriaIdAndEstatusTrue(Long categoriaId);
    boolean existsByEspacioIdAndEstatusTrue(Long espacioId);
    List<Evento> findByEspacioIdAndEstatusTrue(Long espacioId);

    // Busca por ID exacto, título parcial y nombre o ubicación del espacio.
    @Query("""
        select e from Evento e where e.estatus = :activo
        and (:id is null or e.id = :id)
        and lower(e.titulo) like lower(concat('%', :nombre, '%'))
        and (lower(e.espacio.nombre) like lower(concat('%', :lugar, '%'))
             or lower(e.espacio.ubicacionFisica) like lower(concat('%', :lugar, '%')))
        order by e.titulo
        """)
    List<Evento> buscar(@Param("activo") boolean activo, @Param("id") Long id,
                       @Param("nombre") String nombre, @Param("lugar") String lugar);
}
