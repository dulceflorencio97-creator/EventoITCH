package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final TipoUsuarioRepository tipos;
    private final AutenticacionRepository cuentas;
    private final PasswordEncoder encoder;
    private final org.springframework.transaction.support.TransactionTemplate transacciones;

    public UsuarioService(UsuarioRepository usuarios, TipoUsuarioRepository tipos,
            AutenticacionRepository cuentas, PasswordEncoder encoder, org.springframework.transaction.PlatformTransactionManager manager) {
        this.usuarios = usuarios; this.tipos = tipos; this.cuentas = cuentas; this.encoder = encoder;
        this.transacciones = new org.springframework.transaction.support.TransactionTemplate(manager);
    }

    public List<Usuario> listar() { return usuarios.findAllByOrderByNombreAsc(); }
    public List<TipoUsuario> tipos() { tipo("DOCENTE"); tipo("ORGANIZADOR"); return tipos.findAllByOrderByNombreAsc(); }
    public boolean faltaAdministrador() { return cuentas.count() == 0; }

    public Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));
    }

    public Autenticacion cuenta(Long usuarioId) {
        return cuentas.findByUsuarioId(usuarioId).orElseThrow(() -> new IllegalArgumentException("Cuenta no encontrada."));
    }

    public Usuario actual(String username) {
        var cuenta = cuentas.findByUsername(username).orElseThrow(() -> new IllegalArgumentException("Cuenta no encontrada."));
        Usuario usuario = cuenta.getUsuario();
        if (!usuario.isEstatus() || !usuario.getTipoUsuario().isEstatus())
            throw new org.springframework.security.access.AccessDeniedException("Cuenta inactiva.");
        return usuario;
    }

    public TipoUsuario tipo(String nombre) {
        return tipos.findByNombre(nombre).orElseGet(() -> {
            TipoUsuario tipo = new TipoUsuario(); tipo.setNombre(nombre); return tipos.save(tipo);
        });
    }

    // Solo la primera ejecución permite crear el administrador sin iniciar sesión.
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public synchronized void crearPrimero(Usuario datos, String username, String password) {
        // Se completa la transacción antes de permitir otra solicitud de configuración.
        transacciones.executeWithoutResult(estado -> {
            if (!faltaAdministrador()) throw new IllegalArgumentException("La configuración inicial ya terminó.");
            datos.setId(null);
            guardar(datos, tipo("ADMINISTRADOR").getId(), username, password);
            tipo("ESTUDIANTE"); tipo("INVITADO"); tipo("DOCENTE"); tipo("ORGANIZADOR");
        });
    }

    // El formulario público siempre crea ESTUDIANTE, sin aceptar un rol enviado por el navegador.
    public void registrarEstudiante(Usuario datos, String username, String password) {
        if (faltaAdministrador()) throw new IllegalArgumentException("Primero configura el administrador.");
        datos.setId(null);
        guardar(datos, tipo("ESTUDIANTE").getId(), username, password);
    }

    public void registrarMaestro(Usuario datos, String username, String password) {
        datos.setId(null);
        guardar(datos, tipo("DOCENTE").getId(), username, password);
    }

    public void guardar(Usuario datos, Long tipoId, String username, String password) {
        String nombre = texto(datos.getNombre(), 100, "nombre");
        String apellidos = texto(datos.getApellidos(), 150, "apellidos");
        String control = texto(datos.getNumeroControl(), 30, "matrícula o identificador").toUpperCase(Locale.ROOT);
        String email = texto(datos.getEmail(), 254, "correo").toLowerCase(Locale.ROOT);
        username = texto(username, 80, "usuario").toLowerCase(Locale.ROOT);
        if (!username.matches("[a-z0-9._-]{3,80}")) throw new IllegalArgumentException("El usuario admite letras, números, punto, guion y guion bajo; mínimo 3 caracteres.");
        if (!email.matches("[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+")) throw new IllegalArgumentException("Correo inválido.");
        if (datos.getTelefono() != null && datos.getTelefono().length() > 20) throw new IllegalArgumentException("Teléfono demasiado largo.");
        TipoUsuario tipo = tipos.findById(tipoId).orElseThrow(() -> new IllegalArgumentException("Selecciona un tipo de usuario."));
        if (!tipo.isEstatus()) throw new IllegalArgumentException("Tipo de usuario inactivo.");
        Usuario usuario = datos.getId() == null ? new Usuario() : buscar(datos.getId());
        Autenticacion cuenta = usuario.getId() == null ? new Autenticacion() : cuenta(usuario.getId());
        if (usuario.getId() != null && usuario.isEstatus() && "ADMINISTRADOR".equals(usuario.getTipoUsuario().getNombre())
                && !"ADMINISTRADOR".equals(tipo.getNombre()) && usuarios.countByEstatusTrueAndTipoUsuarioNombre("ADMINISTRADOR") <= 1)
            throw new IllegalArgumentException("Debe permanecer un administrador activo.");
        if (usuarios.findByNumeroControl(control).filter(u -> !u.getId().equals(usuario.getId())).isPresent()
                || usuarios.findByEmail(email).filter(u -> !u.getId().equals(usuario.getId())).isPresent()
                || cuentas.findByUsername(username).filter(c -> !Objects.equals(c.getId(), cuenta.getId())).isPresent())
            throw new IllegalArgumentException("La matrícula, el correo o el usuario ya existen. Revisa también los inactivos.");
        if (cuenta.getId() == null || (password != null && !password.isEmpty())) {
            if (password == null || password.length() < 8 || password.length() > 60)
                throw new IllegalArgumentException("La contraseña debe tener entre 8 y 60 caracteres.");
            cuenta.setPasswordHash(encoder.encode(password));
        }
        usuario.setNombre(nombre); usuario.setApellidos(apellidos); usuario.setNumeroControl(control);
        usuario.setEmail(email); usuario.setTelefono(datos.getTelefono()); usuario.setTipoUsuario(tipo);
        usuarios.saveAndFlush(usuario);
        cuenta.setUsuario(usuario); cuenta.setUsername(username); cuentas.saveAndFlush(cuenta);
    }

    public void cambiarEstatus(Long id, boolean activo, String username) {
        Usuario usuario = buscar(id);
        if (!activo && usuario.getId().equals(actual(username).getId())) throw new IllegalArgumentException("No puedes desactivar tu propia cuenta.");
        if (!activo && "ADMINISTRADOR".equals(usuario.getTipoUsuario().getNombre())
                && usuarios.countByEstatusTrueAndTipoUsuarioNombre("ADMINISTRADOR") <= 1)
            throw new IllegalArgumentException("Debe permanecer un administrador activo.");
        usuario.setEstatus(activo);
    }

    public void cambiarTipo(Long id, boolean activo) {
        TipoUsuario tipo = tipos.findById(id).orElseThrow();
        if (!activo && usuarios.existsByTipoUsuarioIdAndEstatusTrue(id))
            throw new IllegalArgumentException("El tipo tiene usuarios activos.");
        tipo.setEstatus(activo);
    }

    public void crearTipo(String nombre) {
        nombre = texto(nombre, 30, "tipo").toUpperCase(Locale.ROOT);
        // Se limitan a los roles que tienen permisos implementados.
        if (!List.of("ADMINISTRADOR", "ESTUDIANTE", "INVITADO", "DOCENTE", "ORGANIZADOR").contains(nombre))
            throw new IllegalArgumentException("Tipos disponibles: ADMINISTRADOR, ESTUDIANTE, INVITADO, DOCENTE y ORGANIZADOR.");
        tipo(nombre).setEstatus(true);
    }

    private String texto(String valor, int maximo, String campo) {
        if (valor == null || valor.isBlank() || valor.strip().length() > maximo)
            throw new IllegalArgumentException("Revisa el campo " + campo + ".");
        return valor.strip();
    }
}
