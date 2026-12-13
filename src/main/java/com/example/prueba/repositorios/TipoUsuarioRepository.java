package com.example.prueba.repositorios;
import com.example.prueba.modelos.TipoUsuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TipoUsuarioRepository extends JpaRepository<TipoUsuario, Long> {
    Optional<TipoUsuario> findByNombre(String nombre);
    List<TipoUsuario> findAllByOrderByNombreAsc();
}
