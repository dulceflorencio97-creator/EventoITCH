package com.example.prueba.repositorios;
import com.example.prueba.modelos.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.numeroControl = :control")
    java.util.Optional<Usuario> bloquearPorControl(@org.springframework.data.repository.query.Param("control") String control);
    Optional<Usuario> findByNumeroControl(String numeroControl);
    Optional<Usuario> findByEmail(String email);
    List<Usuario> findAllByOrderByNombreAsc();
    long countByEstatusTrueAndTipoUsuarioNombre(String nombre);
    boolean existsByTipoUsuarioIdAndEstatusTrue(Long tipoUsuarioId);
}
