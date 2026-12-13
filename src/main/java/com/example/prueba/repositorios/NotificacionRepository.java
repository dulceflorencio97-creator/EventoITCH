package com.example.prueba.repositorios;

import com.example.prueba.modelos.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> { boolean existsByEventoIdAndTipoAndTitulo(Long eventoId,String tipo,String titulo);
    List<Notificacion> findByInscripcionUsuarioIdOrderByFechaEnvioDescIdDesc(Long usuarioId);
    @org.springframework.data.jpa.repository.Query("select n from Notificacion n left join n.inscripcion i where n.destinatario.id = :id or (n.destinatario is null and i.usuario.id = :id) order by n.fechaEnvio desc, n.id desc")
    List<Notificacion> personales(@org.springframework.data.repository.query.Param("id") Long id);
    List<Notificacion> findAllByOrderByFechaEnvioDescIdDesc();
    List<Notificacion> findByInscripcionEventoIdOrderByFechaEnvioDesc(Long eventoId);
}
