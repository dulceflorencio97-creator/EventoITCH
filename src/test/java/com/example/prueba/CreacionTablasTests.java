package com.example.prueba;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:creacion_automatica;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=update"
})
class CreacionTablasTests {
    @Autowired DataSource dataSource;

    @Test void generaLasTablasEnUnaBaseVacia() throws Exception {
        try (var conexion = dataSource.getConnection()) {
            for (String tabla : new String[]{"CATEGORIAS", "ESPACIOS", "EVENTOS", "AGENDA", "INSCRIPCIONES",
                    "ASISTENCIAS", "CODIGOS_QR", "CONSTANCIAS", "NOTIFICACIONES", "USUARIOS", "TIPOS_USUARIO", "AUTENTICACION", "SOLICITUDES_PARTICIPACION", "DIAS_HABILITADOS", "ASISTENCIAS_SESION"}) {
                try (var tablas = conexion.getMetaData().getTables(null, "PUBLIC", tabla, new String[]{"TABLE"})) {
                    assertTrue(tablas.next(), tabla);
                }
            }
        }
    }
}
