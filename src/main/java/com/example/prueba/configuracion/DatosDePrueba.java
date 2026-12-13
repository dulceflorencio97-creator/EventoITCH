package com.example.prueba.configuracion;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.HorarioService;
import com.example.prueba.servicios.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de prueba: "Para probar, traer registros de asistencia de días pasados".
 *
 * Al iniciar el sistema crea un evento que ya ocurrió en los últimos 5 días hábiles,
 * con 3 alumnos inscritos y su asistencia de cada día:
 *   - alumno1 asistió 5 de 5 días (100%) -> sí obtiene constancia.
 *   - alumno2 asistió 4 de 5 días (80%)  -> sí obtiene constancia (el evento pide 80%).
 *   - alumno3 asistió 2 de 5 días (40%)  -> no obtiene constancia.
 *
 * Solo se crean una vez. Para apagarlo, poner eventoitch.datos-prueba=false
 * en application.properties.
 */
@Component
@org.springframework.core.annotation.Order(2) // Después de crear las cuentas iniciales.
public class DatosDePrueba implements ApplicationRunner {

    private static final String TITULO = "Taller de prueba (días pasados)";

    private final boolean activo;
    private final String contrasenaDemo;
    private final EventoRepository eventos;
    private final CategoriaRepository categorias;
    private final EspacioRepository espacios;
    private final AgendaRepository agenda;
    private final InscripcionRepository inscripciones;
    private final AsistenciaRepository asistencias;
    private final AsistenciaSesionRepository asistenciasSesion;
    private final UsuarioRepository usuarios;
    private final UsuarioService usuarioService;
    private final HorarioService horario;

    public DatosDePrueba(@Value("${eventoitch.datos-prueba:false}") boolean activo,
                         EventoRepository eventos, CategoriaRepository categorias, EspacioRepository espacios,
                         AgendaRepository agenda, InscripcionRepository inscripciones,
                         AsistenciaRepository asistencias, AsistenciaSesionRepository asistenciasSesion,
                         UsuarioRepository usuarios, UsuarioService usuarioService, HorarioService horario,
                         @Value("${eventoitch.seed-password:}") String contrasenaDemo) {
        this.activo = activo;
        this.eventos = eventos;
        this.categorias = categorias;
        this.espacios = espacios;
        this.agenda = agenda;
        this.inscripciones = inscripciones;
        this.asistencias = asistencias;
        this.asistenciasSesion = asistenciasSesion;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
        this.horario = horario;
        this.contrasenaDemo = contrasenaDemo;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Si está apagado o el evento de prueba ya existe, no se hace nada.
        if (!activo) return;
        if (contrasenaDemo == null || contrasenaDemo.isBlank()) {
            throw new IllegalStateException("Define EVENTOITCH_SEEDPASSWORD para habilitar los datos de prueba.");
        }
        boolean yaExiste = eventos.findAll().stream().anyMatch(e -> TITULO.equals(e.getTitulo()));
        if (yaExiste) return;

        // 1. Categoría y espacio del evento.
        Categoria categoria = categorias.findByNombre("Pruebas").orElseGet(() -> {
            Categoria nueva = new Categoria();
            nueva.setNombre("Pruebas");
            nueva.setDescripcion("Categoría para los datos de prueba.");
            return categorias.save(nueva);
        });
        Espacio espacio = espacios.findByNombre("Aula de prueba").orElseGet(() -> {
            Espacio nuevo = new Espacio();
            nuevo.setNombre("Aula de prueba");
            nuevo.setCapacidad(30);
            nuevo.setUbicacionFisica("Edificio A");
            return espacios.save(nuevo);
        });

        // 2. Evento con 80% de asistencia mínima para la constancia.
        Evento evento = new Evento();
        evento.setTitulo(TITULO);
        evento.setDescripcion("Evento que ya ocurrió, para revisar asistencias, porcentajes y constancias.");
        evento.setCategoria(categoria);
        evento.setEspacio(espacio);
        evento.setOrganizador("Organizador de prueba");
        evento.setCupoMaximo(30);
        evento.setPorcentajeAsistencia(80);
        evento.setEstado("PROGRAMADO");
        eventos.save(evento);

        // 3. Una sesión por cada uno de los últimos 5 días hábiles, de 10:00 a 12:00.
        List<Agenda> sesiones = new ArrayList<>();
        for (LocalDate dia : ultimosDiasHabiles(5)) {
            Agenda sesion = new Agenda();
            sesion.setEvento(evento);
            sesion.setEspacio(espacio);
            sesion.setFecha(dia);
            sesion.setFechaHasta(dia);
            sesion.setHoraInicio(LocalTime.of(10, 0));
            sesion.setHoraFin(LocalTime.of(12, 0));
            sesiones.add(agenda.save(sesion));
        }

        // 4. Tres alumnos con cuántos días asistió cada uno.
        inscribir(evento, sesiones, crearAlumno(1, "Ana", "López"), 5);
        inscribir(evento, sesiones, crearAlumno(2, "Luis", "Martínez"), 4);
        inscribir(evento, sesiones, crearAlumno(3, "Sofía", "Hernández"), 2);
    }

    // Crea la cuenta de demostración, o reutiliza la que ya exista.
    private Usuario crearAlumno(int numero, String nombre, String apellidos) {
        String control = "PRUEBA00" + numero;
        return usuarios.findByNumeroControl(control).orElseGet(() -> {
            Usuario datos = new Usuario();
            datos.setNombre(nombre);
            datos.setApellidos(apellidos);
            datos.setNumeroControl(control);
            datos.setEmail("alumno" + numero + "@prueba.com");
            Long tipoEstudiante = usuarioService.tipo("ESTUDIANTE").getId();
            usuarioService.guardar(datos, tipoEstudiante, "alumno" + numero, contrasenaDemo);
            return usuarios.findByNumeroControl(control).orElseThrow();
        });
    }

    // Inscribe al alumno y marca "presente" en los primeros días y "ausente" en el resto.
    private void inscribir(Evento evento, List<Agenda> sesiones, Usuario alumno, int diasAsistidos) {
        Inscripcion inscripcion = new Inscripcion();
        inscripcion.setEvento(evento);
        inscripcion.setUsuario(alumno);
        inscripcion.setMatricula(alumno.getNumeroControl());
        inscripcion.setEstudiante(alumno.getNombre() + " " + alumno.getApellidos());
        inscripcion.setCorreo(alumno.getEmail());
        inscripcion.setFechaInscripcion(sesiones.get(0).getFecha().minusDays(3).atTime(9, 0));
        inscripcion.setEstado("INSCRITO");
        inscripciones.save(inscripcion);

        Asistencia ultimaEntrada = null;
        for (int i = 0; i < sesiones.size(); i++) {
            Agenda sesion = sesiones.get(i);
            boolean presente = i < diasAsistidos;

            AsistenciaSesion registro = new AsistenciaSesion();
            registro.setInscripcion(inscripcion);
            registro.setAgenda(sesion);
            registro.setPresente(presente);
            registro.setEntrada(sesion.getFecha().atTime(9, 50));
            registro.setMetodo(presente ? "MANUAL" : "AUSENTE");
            asistenciasSesion.save(registro);

            // La tabla de asistencias guarda la última entrada, como lo hacen las pantallas del sistema.
            if (presente) {
                if (ultimaEntrada == null) ultimaEntrada = new Asistencia();
                ultimaEntrada.setInscripcion(inscripcion);
                ultimaEntrada.setAsistio(true);
                ultimaEntrada.setFechaHoraEntrada(registro.getEntrada());
                ultimaEntrada.setMetodoValidacion("MANUAL");
            }
        }
        if (ultimaEntrada != null) asistencias.save(ultimaEntrada);
    }

    // Regresa los últimos días de lunes a viernes antes de hoy, del más antiguo al más reciente.
    private List<LocalDate> ultimosDiasHabiles(int cantidad) {
        List<LocalDate> dias = new ArrayList<>();
        LocalDate dia = horario.ahora().toLocalDate().minusDays(1);
        while (dias.size() < cantidad) {
            if (dia.getDayOfWeek() != DayOfWeek.SATURDAY && dia.getDayOfWeek() != DayOfWeek.SUNDAY) dias.add(0, dia);
            dia = dia.minusDays(1);
        }
        return dias;
    }
}
