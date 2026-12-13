package com.example.prueba.configuracion;

import com.example.prueba.modelos.Usuario;
import com.example.prueba.repositorios.AutenticacionRepository;
import com.example.prueba.servicios.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Cuentas iniciales opcionales para ambientes de demostración.
 * Requieren EVENTOITCH_SEEDPASSWORD si la opción se habilita.
 */
@Component
@Order(1) // Se ejecuta antes que los datos de prueba.
public class CuentasIniciales implements ApplicationRunner {

    private final boolean activo;
    private final UsuarioService usuarios;
    private final AutenticacionRepository cuentas;
    private final String contrasenaInicial;

    public CuentasIniciales(@Value("${eventoitch.cuentas-iniciales:false}") boolean activo,
                            UsuarioService usuarios, AutenticacionRepository cuentas,
                            @Value("${eventoitch.seed-password:}") String contrasenaInicial) {
        this.activo = activo;
        this.usuarios = usuarios;
        this.cuentas = cuentas;
        this.contrasenaInicial = contrasenaInicial;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!activo) return;
        if (contrasenaInicial == null || contrasenaInicial.isBlank()) {
            throw new IllegalStateException("Define EVENTOITCH_SEEDPASSWORD para habilitar las cuentas iniciales.");
        }
        crear("ADMINISTRADOR", "admin", contrasenaInicial, "Administrador", "Del Sistema", "ADMIN001");
        crear("ESTUDIANTE", "alumno", contrasenaInicial, "Alumno", "De Ejemplo", "ALUMNO001");
        crear("DOCENTE", "maestro", contrasenaInicial, "Maestro", "De Ejemplo", "DOCENTE001");
        crear("INVITADO", "invitado", contrasenaInicial, "Invitado", "De Ejemplo", "INVITADO001");
        // También deja listo el rol de organizador para que el admin lo pueda asignar.
        usuarios.tipo("ORGANIZADOR");
    }

    private void crear(String rol, String usuario, String contrasena, String nombre, String apellidos, String control) {
        if (cuentas.findByUsername(usuario).isPresent()) return; // ya existe, no se toca
        Usuario datos = new Usuario();
        datos.setNombre(nombre);
        datos.setApellidos(apellidos);
        datos.setNumeroControl(control);
        datos.setEmail(usuario + "@eventoitch.com");
        try {
            usuarios.guardar(datos, usuarios.tipo(rol).getId(), usuario, contrasena);
        } catch (IllegalArgumentException ex) {
            // Por ejemplo, si la matrícula o el correo ya los usa otra cuenta. El sistema arranca de todos modos.
            System.out.println("No se creó la cuenta " + usuario + ": " + ex.getMessage());
        }
    }
}
