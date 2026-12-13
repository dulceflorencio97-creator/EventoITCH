package com.example.prueba.repositorios;

import com.example.prueba.modelos.Categoria;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

// Accede a la tabla de categorías mediante Spring Data JPA.
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    List<Categoria> findByEstatusOrderByNombreAsc(boolean estatus);
    List<Categoria> findByEstatusAndNombreContainingIgnoreCaseOrderByNombreAsc(boolean estatus, String nombre);
    Optional<Categoria> findByNombre(String nombre);
}
