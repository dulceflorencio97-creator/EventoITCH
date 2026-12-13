package com.example.prueba.configuracion;

import javax.sql.DataSource;
import java.sql.DatabaseMetaData;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class ActualizacionNotificaciones implements ApplicationRunner {
    private final DataSource datos;
    public ActualizacionNotificaciones(DataSource datos) { this.datos=datos; }

    // Las solicitudes también generan avisos antes de que exista una inscripción.
    // Ajusta una sola vez la columna de las bases creadas con la versión anterior.
    @Override
    public void run(ApplicationArguments argumentos) throws Exception {
        try (var conexion = datos.getConnection()) {
            var metadata = conexion.getMetaData();
            if (!metadata.getDatabaseProductName().equals("MySQL")) return;
            boolean actualizar;
            try (var columna = metadata.getColumns(conexion.getCatalog(),null,"notificaciones","inscripcion_id")) {
                actualizar = columna.next() && columna.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls;
            }
            if (actualizar) {
                try (var consulta = conexion.createStatement()) {
                    consulta.executeUpdate("ALTER TABLE notificaciones MODIFY COLUMN inscripcion_id BIGINT NULL");
                }
            }
        }
    }
}
