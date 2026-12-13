package com.example.prueba.repositorios;
import com.example.prueba.modelos.Autenticacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AutenticacionRepository extends JpaRepository<Autenticacion, Long> {
    Optional<Autenticacion> findByUsername(String username);
    Optional<Autenticacion> findByUsuarioId(Long usuarioId);
}
