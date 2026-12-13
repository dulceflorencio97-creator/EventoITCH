package com.example.prueba.repositorios;

import com.example.prueba.modelos.CodigoQr;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface CodigoQrRepository extends JpaRepository<CodigoQr, Long> {
    Optional<CodigoQr> findByInscripcionId(Long inscripcionId);
    Optional<CodigoQr> findByCodigoHash(String codigoHash);
}
