package com.example.prueba;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import java.net.*;
import java.net.http.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "spring.datasource.url=jdbc:h2:mem:seguridad;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UsuariosSeguridadTests {
    @Value("${local.server.port}") int port;
    @org.springframework.test.context.bean.override.mockito.MockitoBean ClimaService clima;
    @org.springframework.test.context.bean.override.mockito.MockitoBean java.time.Clock reloj;
    @Autowired UsuarioService usuarios;
    @Autowired UsuarioRepository perfiles;
    @Autowired AutenticacionRepository cuentas;
    @Autowired CategoriaRepository categorias;
    @Autowired EspacioRepository espacios;
    @Autowired EventoRepository eventos;
    @Autowired AgendaRepository agenda;
    @Autowired InscripcionRepository inscripciones;
    @Autowired AsistenciaRepository asistencias;
    @Autowired AlumnoService alumnos;
    @Autowired SolicitudParticipacionRepository solicitudes;
    @Autowired SolicitudParticipacionService participacionDocente;
    @Autowired AccesoEventoService acceso;
    @Autowired AgendaService programacion;
    @Autowired CodigoQrRepository codigos;
    @Autowired AsistenciaSesionRepository entradasSesion;
    @Autowired NotificacionRepository avisos;

    HttpClient cliente() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }
    HttpResponse<String> get(HttpClient c, String path) throws Exception {
        return c.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    HttpResponse<String> post(HttpClient c, String path, String body, String formulario) throws Exception {
        String html = get(c, formulario).body();
        var matcher = java.util.regex.Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
        assertTrue(matcher.find(), html);
        return c.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path))
            .header("Content-Type","application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body+"&_csrf="+matcher.group(1))).build(),HttpResponse.BodyHandlers.ofString());
    }
    Usuario perfil(String nombre, String control) {
        Usuario u = new Usuario(); u.setNombre(nombre); u.setApellidos("Prueba");
        u.setNumeroControl(control); u.setEmail(control+"@example.invalid"); return u;
    }
    void login(HttpClient c, String user) throws Exception {
        assertEquals(302, post(c,"/login","username="+user+"&password=Prueba1234","/login").statusCode());
    }

    @Test void permisosInscripcionPropiedadYInvitados() throws Exception {
        org.mockito.Mockito.when(reloj.getZone()).thenReturn(java.time.ZoneId.of("America/Mexico_City"));
        org.mockito.Mockito.when(reloj.instant()).thenReturn(java.time.LocalDate.now().atTime(8,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        HttpClient admin = cliente();
        assertEquals(302,get(admin,"/evento/listarevento").statusCode());
        assertTrue(get(admin,"/login").body().contains("Registrarme como alumno"));
        assertTrue(get(admin,"/configuracion-inicial").body().contains("Configurar primer administrador"));
        assertEquals(302,post(admin,"/configuracion-inicial",
            "nombre=Admin&apellidos=Prueba&numeroControl=ADMIN&email=admin%40example.invalid&username=admin&password=Prueba1234",
            "/configuracion-inicial").statusCode());
        assertEquals(302,get(admin,"/configuracion-inicial").statusCode());
        login(admin,"admin");
        assertEquals(200,get(admin,"/usuario").statusCode());
        assertEquals(200,get(admin,"/usuario/nuevo").statusCode());
        assertEquals(200,get(admin,"/tipo-usuario").statusCode());
        String registro = get(cliente(),"/registro").body();
        assertTrue(registro.contains("Registro de alumno"));
        assertTrue(registro.contains("Crear cuenta"));
        assertFalse(registro.contains("RFC"));
        assertFalse(registro.contains("name=\"tipoId\""));
        String altaMaestro = get(admin,"/usuario/maestro/nuevo").body();
        assertTrue(altaMaestro.contains("Registrar maestro"));
        assertTrue(altaMaestro.contains("RFC"));
        assertFalse(altaMaestro.contains("name=\"tipoId\""));
        assertEquals(302, get(cliente(),"/usuario/maestro/nuevo").statusCode());
        assertEquals(302, post(admin,"/usuario/maestro/guardar",
            "nombre=Maestro&apellidos=Prueba&numeroControl=RFC001&email=maestro%40example.invalid&username=maestro&password=Prueba1234&tipoId="+usuarios.tipo("ADMINISTRADOR").getId(),
            "/usuario/maestro/nuevo").statusCode());
        assertEquals("DOCENTE",perfiles.findByNumeroControl("RFC001").orElseThrow().getTipoUsuario().getNombre());
        assertEquals(200, post(admin,"/usuario/maestro/guardar",
            "nombre=Maestro&apellidos=Prueba&numeroControl=RFC001&email=maestro%40example.invalid&username=maestro&password=Prueba1234",
            "/usuario/maestro/nuevo").statusCode());

        HttpClient ana = cliente(), otra = cliente(), invitado = cliente();
        assertEquals(302,post(ana,"/registro",
            "nombre=Ana&apellidos=Prueba&numeroControl=A001&email=ana%40example.invalid&username=ana&password=Prueba1234&tipoId=1&estatus=true",
            "/registro").statusCode());
        assertEquals("ESTUDIANTE",perfiles.findByNumeroControl("A001").orElseThrow().getTipoUsuario().getNombre());
        assertNotEquals("Prueba1234",cuentas.findByUsername("ana").orElseThrow().getPasswordHash());
        usuarios.registrarEstudiante(perfil("Otra","A002"),"otra","Prueba1234");
        usuarios.guardar(perfil("Invitado","I001"),usuarios.tipo("INVITADO").getId(),"invitado","Prueba1234");
        login(ana,"ana"); login(otra,"otra"); login(invitado,"invitado");
        assertNotNull(cuentas.findByUsername("ana").orElseThrow().getUltimoAcceso());
        assertEquals(403,get(ana,"/usuario").statusCode());
        assertEquals(403,get(ana,"/usuario/maestro/nuevo").statusCode());
        assertEquals(403,post(ana,"/usuario/maestro/guardar",
            "nombre=Intruso&apellidos=Prueba&numeroControl=RFC002&email=intruso%40example.invalid&username=intruso&password=Prueba1234",
            "/alumno/eventos").statusCode());
        assertTrue(perfiles.findByNumeroControl("RFC002").isEmpty());
        assertEquals(403,get(ana,"/notificaciones").statusCode());
        assertEquals(403,get(ana,"/evento/listarevento").statusCode());

        Categoria cat = new Categoria(); cat.setNombre("Académico"); categorias.save(cat);
        Espacio esp = new Espacio(); esp.setNombre("Aula"); esp.setCapacidad(30); esp.setUbicacionFisica("Edificio A"); espacios.save(esp);
        Evento ev = new Evento(); ev.setTitulo("Taller"); ev.setDescripcion("Prueba"); ev.setCategoria(cat);
        ev.setEspacio(esp); ev.setOrganizador("Admin"); ev.setCupoMaximo(1); eventos.save(ev);
        Agenda sesion = new Agenda(); sesion.setEvento(ev); sesion.setEspacio(esp);
        sesion.setFecha(java.time.LocalDate.now().plusDays(1)); sesion.setHoraInicio(java.time.LocalTime.of(10,0));
        sesion.setHoraFin(java.time.LocalTime.of(11,0)); agenda.save(sesion);
        Long id = ev.getId();
        assertTrue(get(ana,"/alumno/eventos").body().contains("Taller"));
        assertEquals(302,post(ana,"/alumno/inscribir/"+id,"","/alumno/eventos").statusCode());
        Long propia = inscripciones.findByEventoIdAndMatricula(id,"A001").orElseThrow().getId();
        assertEquals(403,get(ana,"/participacion/"+id).statusCode());
        assertEquals(403,post(invitado,"/alumno/inscribir/"+id,"","/alumno/eventos").statusCode());
        assertEquals(403,post(otra,"/alumno/qr/"+propia,"","/alumno/inscripciones").statusCode());
        assertEquals(403,post(otra,"/alumno/cancelar/"+propia,"","/alumno/inscripciones").statusCode());
        assertEquals(403,post(otra,"/alumno/constancia/"+propia,"","/alumno/inscripciones").statusCode());
        assertEquals(200,post(ana,"/alumno/qr/"+propia,"","/alumno/inscripciones").statusCode());
        assertTrue(get(otra,"/alumno/notificaciones").body().contains("No tienes notificaciones"));
        var aviso = avisos.findByInscripcionUsuarioIdOrderByFechaEnvioDescIdDesc(perfiles.findByNumeroControl("A001").orElseThrow().getId()).get(0);
        assertEquals(403,post(otra,"/alumno/notificaciones/"+aviso.getId(),"","/alumno/notificaciones").statusCode());
        assertEquals(302,post(ana,"/alumno/notificaciones/"+aviso.getId(),"","/alumno/notificaciones").statusCode());

        Long invitadoId=perfiles.findByNumeroControl("I001").orElseThrow().getId();
        assertEquals(302,post(admin,"/participacion/"+id+"/inscribir-usuario","usuarioId="+invitadoId,"/participacion/"+id).statusCode());
        assertEquals("EN_LISTA_ESPERA",inscripciones.findByEventoIdAndMatricula(id,"I001").orElseThrow().getEstado());
        assertEquals(302,post(ana,"/alumno/cancelar/"+propia,"","/alumno/inscripciones").statusCode());
        Long invitacion=inscripciones.findByEventoIdAndMatricula(id,"I001").orElseThrow().getId();
        assertEquals("INSCRITO",inscripciones.findById(invitacion).orElseThrow().getEstado());
        assertTrue(get(invitado,"/alumno/notificaciones").body().contains("Lugar disponible"));
        org.mockito.Mockito.when(reloj.instant()).thenReturn(sesion.getFecha().atTime(10,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        acceso.asistirManual(id,invitacion);
        var pdf=post(invitado,"/alumno/constancia/"+invitacion,"","/alumno/inscripciones");
        assertEquals(200,pdf.statusCode()); assertTrue(pdf.body().startsWith("%PDF"));
        assertTrue(get(invitado,"/alumno/inscripciones").body().contains("Ver y descargar"));
        assertFalse(get(ana,"/alumno/inscripciones").body().contains("Invitado"));

        // El docente necesita aprobación; otro organizador no puede resolver su solicitud.
        usuarios.guardar(perfil("Organizador","O001"),usuarios.tipo("ORGANIZADOR").getId(),"organizador","Prueba1234");
        usuarios.guardar(perfil("Ajeno","O002"),usuarios.tipo("ORGANIZADOR").getId(),"ajeno","Prueba1234");
        usuarios.guardar(perfil("Docente","D001"),usuarios.tipo("DOCENTE").getId(),"docente","Prueba1234");
        usuarios.guardar(perfil("Denegado","D002"),usuarios.tipo("DOCENTE").getId(),"denegado","Prueba1234");
        HttpClient docente=cliente(), organizador=cliente(), ajeno=cliente(), denegado=cliente();
        login(docente,"docente"); login(organizador,"organizador"); login(ajeno,"ajeno"); login(denegado,"denegado");
        Evento actualizado=eventos.findById(id).orElseThrow(); actualizado.setCupoMaximo(10);
        actualizado.setOrganizadorUsuario(perfiles.findByNumeroControl("O001").orElseThrow()); eventos.save(actualizado);
        assertTrue(get(docente,"/alumno/eventos").body().contains("Solicitar participación"));
        assertEquals(403,post(docente,"/alumno/inscribir/"+id,"","/alumno/eventos").statusCode());
        assertEquals(403,get(organizador,"/usuario").statusCode());
        assertEquals(200,get(admin,"/evento/editar/"+id).statusCode());
        alumnos.inscribirUsuario(id,perfiles.findByNumeroControl("D001").orElseThrow());
        Long docenteInscripcion=inscripciones.findByEventoIdAndMatricula(id,"D001").orElseThrow().getId();
        assertEquals(403,post(docente,"/alumno/qr/"+docenteInscripcion,"","/alumno/inscripciones").statusCode());
        assertEquals(403,post(docente,"/alumno/constancia/"+docenteInscripcion,"","/alumno/inscripciones").statusCode());
        assertTrue(get(docente,"/alumno/notificaciones").body().contains("No tienes notificaciones"));
        assertEquals(302,post(docente,"/alumno/solicitar/"+id,"","/alumno/eventos").statusCode());
        var solicitud=solicitudes.findByEventoIdAndDocenteId(id,perfiles.findByNumeroControl("D001").orElseThrow().getId()).orElseThrow();
        assertTrue(get(organizador,"/organizador/notificaciones").body().contains("solicita participar"));
        assertFalse(get(ajeno,"/organizador/solicitudes").body().contains("Docente Prueba"));
        assertEquals(403,post(ajeno,"/organizador/solicitudes/"+solicitud.getId(),"aprobar=true","/organizador/solicitudes").statusCode());
        assertEquals(302,post(organizador,"/organizador/solicitudes/"+solicitud.getId(),"aprobar=true","/organizador/solicitudes").statusCode());
        assertEquals("APROBADA",solicitudes.findById(solicitud.getId()).orElseThrow().getEstado());
        assertEquals(200,post(docente,"/alumno/qr/"+docenteInscripcion,"","/alumno/inscripciones").statusCode());
        acceso.asistirManual(id,docenteInscripcion);
        assertEquals(200,post(docente,"/alumno/constancia/"+docenteInscripcion,"","/alumno/inscripciones").statusCode());
        assertTrue(get(docente,"/alumno/notificaciones").body().contains("Participación aprobada"));
        assertTrue(get(organizador,"/organizador/notificaciones").body().contains("Participación aprobada"));
        assertEquals(302,post(organizador,"/organizador/solicitudes/"+solicitud.getId(),"aprobar=false","/organizador/solicitudes").statusCode());
        assertEquals("APROBADA",solicitudes.findById(solicitud.getId()).orElseThrow().getEstado());
        assertEquals(302,post(denegado,"/alumno/solicitar/"+id,"","/alumno/eventos").statusCode());
        var solicitudDenegada=solicitudes.findByEventoIdAndDocenteId(id,perfiles.findByNumeroControl("D002").orElseThrow().getId()).orElseThrow();
        assertEquals(302,post(organizador,"/organizador/solicitudes/"+solicitudDenegada.getId(),"aprobar=false","/organizador/solicitudes").statusCode());
        assertEquals("DENEGADA",solicitudes.findById(solicitudDenegada.getId()).orElseThrow().getEstado());
        assertTrue(inscripciones.findByEventoIdAndMatricula(id,"D002").isEmpty());
        assertTrue(get(denegado,"/alumno/notificaciones").body().contains("Participación denegada"));
        assertTrue(get(organizador,"/organizador/notificaciones").body().contains("Participación denegada"));
        usuarios.guardar(perfil("Nuevo docente","D003"),usuarios.tipo("DOCENTE").getId(),"nuevo","Prueba1234");
        participacionDocente.solicitar(id,"nuevo");
        var nuevaSolicitud=solicitudes.findByEventoIdAndDocenteId(id,perfiles.findByNumeroControl("D003").orElseThrow().getId()).orElseThrow();
        participacionDocente.resolver(nuevaSolicitud.getId(),true,"organizador");
        assertEquals("INSCRITO",inscripciones.findByEventoIdAndMatricula(id,"D003").orElseThrow().getEstado());
        assertEquals("D003",inscripciones.findByEventoIdAndMatricula(id,"D003").orElseThrow().getUsuario().getNumeroControl());
        assertFalse(get(invitado,"/alumno/inscripciones").body().contains("<th>Asistencia</th>"));
        // CRUD del organizador y consulta de asistencia del docente.
        assertTrue(get(organizador,"/evento/listarevento").body().contains("Taller"));
        assertFalse(get(ajeno,"/evento/listarevento").body().contains("Taller"));
        assertEquals(403,get(ajeno,"/evento/editar/"+id).statusCode());
        assertEquals(403,get(ajeno,"/agenda/detalle/"+sesion.getId()).statusCode());
        assertEquals(403,get(ajeno,"/participacion/"+id).statusCode());
        assertEquals(403,get(ana,"/docente/asistencias").statusCode());
        assertEquals(403,get(invitado,"/docente/asistencias").statusCode());
        assertTrue(get(docente,"/docente/asistencias?matricula=A001").body().contains("Ana Prueba"));
        assertTrue(get(docente,"/docente/asistencias?matricula=NOEXISTE").body().contains("No hay resultados"));
        assertEquals(403,post(organizador,"/participacion/"+id+"/inscribir-usuario","usuarioId="+perfiles.findByNumeroControl("A002").orElseThrow().getId(),"/participacion/"+id).statusCode());
        assertEquals(302,post(otra,"/alumno/inscribir/"+id,"","/alumno/eventos").statusCode());
        Long alumnoId=inscripciones.findByEventoIdAndMatricula(id,"A002").orElseThrow().getId();
        assertEquals(200,get(docente,"/asistencia?eventoId="+id).statusCode());
        assertTrue(get(organizador,"/asistencia?modo=qr&eventoId="+id).body().contains("Asistencia por QR"));
        assertEquals(403,get(invitado,"/asistencia").statusCode());
        assertEquals(403,get(ajeno,"/asistencia?eventoId="+id).statusCode());
        assertEquals(403,post(docente,"/asistencia/manual","id="+invitacion+"&agendaId="+sesion.getId(),"/asistencia?eventoId="+id).statusCode());
        assertEquals(302,post(docente,"/asistencia/manual","id="+alumnoId+"&agendaId="+sesion.getId(),"/asistencia?eventoId="+id).statusCode());
        assertEquals(200,post(organizador,"/asistencia/constancia/"+alumnoId,"","/asistencia?eventoId="+id).statusCode());
        assertEquals(403,post(docente,"/asistencia/constancia/"+alumnoId,"","/asistencia?eventoId="+id).statusCode());
        assertEquals(200,post(organizador,"/participacion/"+id+"/qr/"+alumnoId,"","/participacion/"+id).statusCode());
        assertEquals(302,post(organizador,"/participacion/"+id+"/editar/"+alumnoId,"estudiante=Otra+Actualizada&correo=otra%40example.invalid","/participacion/"+id).statusCode());
        assertEquals("Otra Actualizada",inscripciones.findById(alumnoId).orElseThrow().getEstudiante());
        assertEquals(403,post(invitado,"/docente/asistencias/"+alumnoId,"agendaId="+sesion.getId(),"/alumno/inscripciones").statusCode());
        assertEquals(403,post(docente,"/docente/asistencias/"+invitacion,"agendaId="+sesion.getId(),"/docente/asistencias").statusCode());
        assertTrue(get(docente,"/docente/asistencias").body().contains("Registrar asistencia"));
        assertEquals(302,post(docente,"/docente/asistencias/"+alumnoId,"agendaId="+sesion.getId(),"/docente/asistencias").statusCode());
        assertTrue(asistencias.findByInscripcionId(alumnoId).orElseThrow().isAsistio());
        assertTrue(get(docente,"/docente/asistencias?matricula=A002&evento=Taller").body().contains("Presente"));
        assertEquals(403,post(docente,"/participacion/"+id+"/asistencia/manual/"+alumnoId,"","/alumno/eventos").statusCode());
        String datosEvento="titulo=Propio&descripcion=Prueba&categoria.id="+cat.getId()+"&espacio.id="+esp.getId()+"&organizador=Organizador&cupoMaximo=2&estado=PROGRAMADO&organizadorUsuario.id="+perfiles.findByNumeroControl("O002").orElseThrow().getId();
        assertEquals(302,post(organizador,"/evento/guardar",datosEvento,"/evento/creareventos").statusCode());
        Evento propio=eventos.findByTituloAndEspacioId("Propio",esp.getId()).orElseThrow();
        assertEquals("O001",propio.getOrganizadorUsuario().getNumeroControl());
        assertEquals(200,get(organizador,"/evento/detalle/"+propio.getId()).statusCode());
        assertEquals(403,post(ajeno,"/evento/eliminar/"+propio.getId(),"","/evento/listarevento").statusCode());
        assertEquals(302,post(organizador,"/evento/guardar","id="+propio.getId()+"&"+datosEvento.replace("titulo=Propio","titulo=Actualizado"),"/evento/editar/"+propio.getId()).statusCode());
        assertEquals("Actualizado",eventos.findById(propio.getId()).orElseThrow().getTitulo());
        var fechaReserva = java.time.LocalDate.now().plusDays(2);
        while (fechaReserva.getDayOfWeek().getValue() >= 6) fechaReserva = fechaReserva.plusDays(1);
        String datosAgenda="evento.id="+propio.getId()+"&fecha="+fechaReserva+"&horaInicio=12:00&horaFin=13:00";
        assertEquals(302,post(organizador,"/agenda/guardar",datosAgenda,"/agenda/crearagenda").statusCode());
        var reserva=agenda.findAll().stream().filter(a -> a.getEvento().getId().equals(propio.getId())).findFirst().orElseThrow();
        assertEquals(200,get(organizador,"/agenda/detalle/"+reserva.getId()).statusCode());
        assertEquals(403,post(ajeno,"/agenda/eliminar/"+reserva.getId(),"","/agenda/listaragenda").statusCode());
        assertEquals(302,post(organizador,"/agenda/guardar","id="+reserva.getId()+"&"+datosAgenda.replace("horaFin=13:00","horaFin=14:00"),"/agenda/editar/"+reserva.getId()).statusCode());
        assertEquals(java.time.LocalTime.of(14,0),agenda.findById(reserva.getId()).orElseThrow().getHoraFin());
        assertEquals(302,post(organizador,"/agenda/eliminar/"+reserva.getId(),"","/agenda/listaragenda").statusCode());
        assertFalse(agenda.findById(reserva.getId()).orElseThrow().isEstatus());
        assertEquals(302,post(organizador,"/evento/eliminar/"+propio.getId(),"","/evento/listarevento").statusCode());
        assertFalse(eventos.findById(propio.getId()).orElseThrow().isEstatus());
        // El clima es público; los avisos y reportes conservan los permisos del organizador.
        var pronostico=new ClimaService.Pronostico(List.of(new ClimaService.Dia(sesion.getFecha(),15,25,80,10,61)),java.time.LocalDateTime.now(),null);
        org.mockito.Mockito.when(clima.consultar()).thenReturn(pronostico);
        assertEquals(200,get(cliente(),"/clima").statusCode());
        assertTrue(get(docente,"/clima").body().contains("Chilpancingo"));
        assertEquals(403,get(ana,"/organizador/alertas").statusCode());
        Evento exterior=eventos.findById(id).orElseThrow(); exterior.setEsAlAireLibre(true); eventos.save(exterior);
        assertTrue(get(organizador,"/organizador/alertas").body().contains("Taller"));
        assertFalse(get(ajeno,"/organizador/alertas").body().contains("Taller"));
        assertEquals(403,post(ajeno,"/organizador/alertas/"+sesion.getId(),"","/organizador/alertas").statusCode());
        assertEquals(302,post(organizador,"/organizador/alertas/"+sesion.getId(),"","/organizador/alertas").statusCode());
        long cantidadAvisos=avisos.count();
        assertTrue(get(otra,"/alumno/notificaciones").body().contains("Aviso de clima"));
        assertFalse(get(ana,"/alumno/notificaciones").body().contains("Aviso de clima"));
        assertTrue(get(organizador,"/organizador/notificaciones").body().contains("Aviso de clima"));
        assertEquals(302,post(organizador,"/organizador/alertas/"+sesion.getId(),"","/organizador/alertas").statusCode());
        assertEquals(cantidadAvisos,avisos.count());
        org.mockito.Mockito.when(clima.consultar()).thenReturn(new ClimaService.Pronostico(List.of(),null,"Sin conexión"));
        assertTrue(get(invitado,"/clima").body().contains("Sin conexión"));
        assertFalse(get(organizador,"/organizador/alertas").body().contains("Notificar inscritos"));
        assertEquals(302,post(organizador,"/organizador/alertas/"+sesion.getId(),"","/organizador/alertas").statusCode());
        assertEquals(cantidadAvisos,avisos.count());
        org.mockito.Mockito.when(clima.consultar()).thenReturn(pronostico);
        assertEquals(200,get(organizador,"/organizador/reportes?eventoId="+id).statusCode());
        assertTrue(get(organizador,"/organizador/reportes?eventoId="+id).body().contains("Otra Actualizada"));
        assertEquals(403,get(ajeno,"/organizador/reportes?eventoId="+id).statusCode());
        assertEquals(403,get(ajeno,"/organizador/reportes/"+id+"/csv").statusCode());
        assertEquals(403,get(invitado,"/organizador/reportes").statusCode());
        var csv=get(organizador,"/organizador/reportes/"+id+"/csv");
        assertEquals(200,csv.statusCode()); assertTrue(csv.body().contains("Otra Actualizada"));
        assertTrue(csv.headers().firstValue("Content-Disposition").orElse("").contains("attachment"));
        // El cambio de rol revoca los permisos anteriores y exige iniciar sesión otra vez.
        assertEquals(200,get(cliente(),"/").statusCode());
        assertFalse(get(cliente(),"/").body().contains("name=\"nombre\""));
        assertEquals(403,get(organizador,"/calendario").statusCode());
        assertEquals(403,post(organizador,"/participacion/"+id+"/asistencia/corregir/"+alumnoId,"agendaId="+sesion.getId()+"&presente=false","/participacion/"+id).statusCode());
        Usuario cambio=perfiles.findByNumeroControl("A001").orElseThrow();
        usuarios.guardar(cambio,usuarios.tipo("ORGANIZADOR").getId(),"ana","");
        assertEquals(302,get(ana,"/alumno/eventos").statusCode()); login(ana,"ana");
        assertEquals(403,get(ana,"/alumno/eventos").statusCode());
        assertEquals(200,get(ana,"/organizador/solicitudes").statusCode());
        usuarios.guardar(usuarios.buscar(cambio.getId()),usuarios.tipo("DOCENTE").getId(),"ana","");
        assertEquals(302,get(ana,"/organizador/solicitudes").statusCode()); login(ana,"ana");
        assertEquals(200,get(ana,"/docente/asistencias").statusCode());
        assertEquals(403,get(ana,"/organizador/solicitudes").statusCode());
        usuarios.guardar(usuarios.buscar(cambio.getId()),usuarios.tipo("ESTUDIANTE").getId(),"ana","");
        assertEquals(302,get(ana,"/docente/asistencias").statusCode()); login(ana,"ana");
        usuarios.cambiarEstatus(perfiles.findByNumeroControl("A001").orElseThrow().getId(),false,"admin");
        assertEquals(302,get(ana,"/alumno/eventos").statusCode());
        var sinCsrf=admin.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/usuario/guardar"))
            .POST(HttpRequest.BodyPublishers.ofString("nombre=SinToken")).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(403,sinCsrf.statusCode());

        // Un rango crea sesiones diarias y cada inscripción conserva un QR propio.
        var inicioRango = java.time.LocalDate.now().plusWeeks(2)
            .with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
        org.mockito.Mockito.when(reloj.instant()).thenReturn(inicioRango.minusDays(1).atTime(8,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        Evento varios = new Evento(); varios.setTitulo("Congreso de dos días"); varios.setDescripcion("Prueba de rango");
        varios.setCategoria(cat); varios.setEspacio(esp); varios.setOrganizador("Admin"); varios.setCupoMaximo(10); eventos.save(varios);
        Agenda rango = new Agenda(); rango.setEvento(varios); rango.setEspacio(esp); rango.setFecha(inicioRango);
        rango.setFechaHasta(inicioRango.plusDays(1)); rango.setHoraInicio(java.time.LocalTime.of(10,0)); rango.setHoraFin(java.time.LocalTime.of(12,0));
        programacion.guardarRango(rango);
        assertEquals(2, agenda.findAll().stream().filter(s -> s.getEvento().getId().equals(varios.getId())).count());
        alumnos.inscribir(varios.getId(), "otra");
        var inscripcionRango = inscripciones.findByEventoIdAndMatricula(varios.getId(),"A002").orElseThrow();
        var pase = alumnos.qr(inscripcionRango.getId(),"otra");
        assertEquals(pase.token(), alumnos.qr(inscripcionRango.getId(),"otra").token());
        assertEquals(inicioRango.plusDays(1).atTime(12,0), pase.vence());
        var imagen = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(Base64.getDecoder().decode(pase.imagen())));
        var fuente = new com.google.zxing.RGBLuminanceSource(imagen.getWidth(), imagen.getHeight(), imagen.getRGB(0,0,imagen.getWidth(),imagen.getHeight(),null,0,imagen.getWidth()));
        var enlace = new com.google.zxing.qrcode.QRCodeReader().decode(new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(fuente)),java.util.Map.of(com.google.zxing.DecodeHintType.PURE_BARCODE,true)).getText();
        assertTrue(enlace.endsWith("/acceso-qr/"+pase.token()));
        alumnos.inscribirUsuario(varios.getId(),perfiles.findByNumeroControl("I001").orElseThrow());
        var otroRegistro = inscripciones.findByEventoIdAndMatricula(varios.getId(),"I001").orElseThrow();
        assertNotEquals(pase.token(), alumnos.qr(otroRegistro.getId(),"invitado").token());
        assertNotEquals(pase.token(), alumnos.qr(alumnoId,"otra").token());
        assertThrows(IllegalArgumentException.class, () -> acceso.asistirQr(id,pase.token()));
        org.mockito.Mockito.when(reloj.instant()).thenReturn(inicioRango.atTime(10,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        assertEquals(200,get(otra,"/acceso-qr/"+pase.token()).statusCode());
        assertEquals(302,get(cliente(),"/acceso-qr/"+pase.token()).statusCode());
        assertEquals(403,get(ajeno,"/acceso-qr/"+pase.token()).statusCode());
        String rutaQr = "/acceso-qr/"+pase.token();
        assertTrue(get(admin,rutaQr).body().contains("registro-automatico"));
        assertTrue(entradasSesion.findByInscripcionIdOrderByEntradaDesc(inscripcionRango.getId()).isEmpty());
        assertTrue(post(docente,rutaQr,"",rutaQr).body().contains("Asistencia registrada correctamente"));
        assertTrue(post(admin,rutaQr,"",rutaQr).body().contains("ya está registrada"));
        assertEquals(1,entradasSesion.findByInscripcionIdOrderByEntradaDesc(inscripcionRango.getId()).size());
        org.mockito.Mockito.when(reloj.instant()).thenReturn(inicioRango.plusDays(1).atTime(10,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        assertTrue(post(docente,rutaQr,"",rutaQr).body().contains("Asistencia registrada correctamente"));
        assertEquals(2,entradasSesion.findByInscripcionIdOrderByEntradaDesc(inscripcionRango.getId()).size());
        assertTrue(post(admin,"/agenda/guardar","evento.id="+varios.getId()+"&espacio.id="+esp.getId()+"&fecha="+inicioRango.plusDays(4)+"&fechaHasta="+inicioRango.plusDays(3)+"&horaInicio=10:00&horaFin=12:00","/agenda/crearagenda").body().contains("fecha final"));
        assertTrue(get(admin,"/evento/detalle/"+varios.getId()).body().contains("Del "+inicioRango.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        var telefono = cliente();
        assertEquals(302,get(telefono,rutaQr).statusCode());
        assertTrue(post(telefono,"/login","username=admin&password=Prueba1234","/login").headers().firstValue("Location").orElse("").contains(rutaQr));
        Agenda ocupado = new Agenda(); ocupado.setEvento(varios); ocupado.setEspacio(esp); ocupado.setFecha(inicioRango.plusDays(3));
        ocupado.setHoraInicio(java.time.LocalTime.of(10,0)); ocupado.setHoraFin(java.time.LocalTime.of(12,0)); programacion.guardar(ocupado);
        Agenda conflictoRango = new Agenda(); conflictoRango.setEvento(varios); conflictoRango.setEspacio(esp); conflictoRango.setFecha(inicioRango.plusDays(2));
        conflictoRango.setFechaHasta(inicioRango.plusDays(3)); conflictoRango.setHoraInicio(java.time.LocalTime.of(10,0)); conflictoRango.setHoraFin(java.time.LocalTime.of(12,0));
        assertThrows(IllegalArgumentException.class, () -> programacion.guardarRango(conflictoRango));
        assertFalse(agenda.findAll().stream().anyMatch(s -> s.getEvento().getId().equals(varios.getId()) && s.getFecha().equals(inicioRango.plusDays(2))));
        // Selección múltiple de alumnos existentes al crear un evento.
        usuarios.registrarEstudiante(perfil("Alumno nuevo","A003"),"alumnonuevo","Prueba1234");
        var altaSeleccion = post(organizador,"/evento/guardar",
            datosEvento.replace("titulo=Propio","titulo=Seleccion").replace("cupoMaximo=2","cupoMaximo=1")+"&continuar=participantes", "/evento/creareventos");
        assertEquals(302,altaSeleccion.statusCode());
        var eventoSeleccion = eventos.findByTituloAndEspacioId("Seleccion",esp.getId()).orElseThrow();
        Agenda fechaSeleccion = new Agenda(); fechaSeleccion.setEvento(eventoSeleccion); fechaSeleccion.setEspacio(esp);
        fechaSeleccion.setFecha(inicioRango.plusDays(4)); fechaSeleccion.setHoraInicio(java.time.LocalTime.of(14,0)); fechaSeleccion.setHoraFin(java.time.LocalTime.of(15,0));
        programacion.guardar(fechaSeleccion);
        String seleccionRuta = "/participacion/"+eventoSeleccion.getId();
        assertTrue(altaSeleccion.headers().firstValue("Location").orElse("").endsWith(seleccionRuta));
        String pantallaSeleccion = get(organizador,seleccionRuta).body();
        assertTrue(pantallaSeleccion.contains("Seleccionar alumnos registrados"));
        assertTrue(pantallaSeleccion.contains("Alumno nuevo Prueba"));
        assertTrue(pantallaSeleccion.contains("Registrado en otros eventos"));
        Long otraId = perfiles.findByNumeroControl("A002").orElseThrow().getId();
        Long nuevoId = perfiles.findByNumeroControl("A003").orElseThrow().getId();
        assertEquals(403,post(ajeno,seleccionRuta+"/inscribir-alumnos","alumnoIds="+otraId,"/organizador/solicitudes").statusCode());
        assertEquals(403,post(otra,seleccionRuta+"/inscribir-alumnos","alumnoIds="+otraId,"/alumno/eventos").statusCode());
        assertEquals(302,post(organizador,seleccionRuta+"/inscribir-alumnos","alumnoIds="+otraId+"&alumnoIds="+perfiles.findByNumeroControl("I001").orElseThrow().getId(),seleccionRuta).statusCode());
        assertEquals(0,inscripciones.countByEventoIdAndEstado(eventoSeleccion.getId(),"INSCRITO"));
        assertEquals(302,post(organizador,seleccionRuta+"/inscribir-alumnos","alumnoIds="+otraId+"&alumnoIds="+otraId+"&alumnoIds="+nuevoId,seleccionRuta).statusCode());
        assertEquals(1,inscripciones.countByEventoIdAndEstado(eventoSeleccion.getId(),"INSCRITO"));
        assertEquals(1,inscripciones.countByEventoIdAndEstado(eventoSeleccion.getId(),"EN_LISTA_ESPERA"));
        assertEquals(otraId,inscripciones.findByEventoIdAndMatricula(eventoSeleccion.getId(),"A002").orElseThrow().getUsuario().getId());
        assertEquals(302,post(admin,seleccionRuta+"/inscribir-alumnos","alumnoIds="+otraId,seleccionRuta).statusCode());
        assertEquals(2,inscripciones.findByEventoIdOrderByFechaInscripcionAscIdAsc(eventoSeleccion.getId()).size());
        // El alumno registra su propia asistencia manual o por QR, sin modificar otras inscripciones.
        usuarios.registrarEstudiante(perfil("Alumno autónomo","AUTO001"),"autonomo","Prueba1234");
        HttpClient autonomo=cliente(); login(autonomo,"autonomo");
        Evento autoEvento=new Evento(); autoEvento.setTitulo("Asistencia propia"); autoEvento.setDescripcion("Registro propio"); autoEvento.setCategoria(cat); autoEvento.setEspacio(esp); autoEvento.setOrganizador("Admin"); autoEvento.setCupoMaximo(10); eventos.save(autoEvento);
        Agenda autoDia=new Agenda(); autoDia.setEvento(autoEvento); autoDia.setEspacio(esp); autoDia.setFecha(java.time.LocalDate.of(2026,12,21)); autoDia.setHoraInicio(java.time.LocalTime.of(15,0)); autoDia.setHoraFin(java.time.LocalTime.of(16,0)); agenda.save(autoDia);
        Agenda autoSegundo=new Agenda(); autoSegundo.setEvento(autoEvento); autoSegundo.setEspacio(esp); autoSegundo.setFecha(autoDia.getFecha().plusDays(1)); autoSegundo.setHoraInicio(autoDia.getHoraInicio()); autoSegundo.setHoraFin(autoDia.getHoraFin()); agenda.save(autoSegundo);
        org.mockito.Mockito.when(reloj.instant()).thenReturn(autoDia.getFecha().atTime(14,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        alumnos.inscribir(autoEvento.getId(),"autonomo"); alumnos.inscribirUsuario(autoEvento.getId(),perfiles.findByNumeroControl("I001").orElseThrow());
        var propiaAuto=inscripciones.findByEventoIdAndMatricula(autoEvento.getId(),"AUTO001").orElseThrow();
        var ajenaAuto=inscripciones.findByEventoIdAndMatricula(autoEvento.getId(),"I001").orElseThrow();
        assertTrue(get(autonomo,"/alumno/inscripciones").body().contains("Registrar mi asistencia manual"));
        assertTrue(get(autonomo,"/alumno/inscripciones").body().contains("Registrar mi asistencia con QR"));
        String propiaManual="/alumno/asistencia/manual/"+propiaAuto.getId();
        assertEquals(302,post(autonomo,propiaManual,"agendaId="+autoDia.getId(),"/alumno/inscripciones").statusCode());
        assertTrue(entradasSesion.findByInscripcionIdOrderByEntradaDesc(propiaAuto.getId()).isEmpty());
        org.mockito.Mockito.when(reloj.instant()).thenReturn(autoDia.getFecha().atTime(15,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        assertEquals(403,post(otra,propiaManual,"agendaId="+autoDia.getId(),"/alumno/inscripciones").statusCode());
        assertEquals(403,post(invitado,"/alumno/asistencia/manual/"+ajenaAuto.getId(),"agendaId="+autoDia.getId(),"/alumno/inscripciones").statusCode());
        var codigoAjeno=alumnos.qr(ajenaAuto.getId(),"invitado");
        String propiaQr="/alumno/asistencia/qr/"+propiaAuto.getId();
        assertEquals(403,post(autonomo,propiaQr,"agendaId="+autoDia.getId()+"&token="+codigoAjeno.token(),"/alumno/inscripciones").statusCode());
        assertEquals(302,post(autonomo,propiaManual,"agendaId="+autoDia.getId(),"/alumno/inscripciones").statusCode());
        assertEquals(1,entradasSesion.findByInscripcionIdOrderByEntradaDesc(propiaAuto.getId()).size());
        assertTrue(get(autonomo,"/alumno/inscripciones").body().contains("Tu asistencia de hoy ya está registrada"));
        assertEquals(400,post(autonomo,"/alumno/constancia/"+propiaAuto.getId(),"","/alumno/inscripciones").statusCode());
        var codigoPropio=alumnos.qr(propiaAuto.getId(),"autonomo");
        assertEquals(200,get(autonomo,"/acceso-qr/"+codigoPropio.token()).statusCode());
        assertEquals(403,get(otra,"/acceso-qr/"+codigoPropio.token()).statusCode());
        assertEquals(403,post(otra,"/acceso-qr/"+codigoPropio.token(),"","/alumno/inscripciones").statusCode());
        assertEquals(302,post(autonomo,propiaQr,"agendaId="+autoDia.getId()+"&token="+codigoPropio.token(),"/alumno/inscripciones").statusCode());
        assertEquals(1,entradasSesion.findByInscripcionIdOrderByEntradaDesc(propiaAuto.getId()).size());
        org.mockito.Mockito.when(reloj.instant()).thenReturn(autoSegundo.getFecha().atTime(15,0).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant());
        String enlacePropio=java.net.URLEncoder.encode("http://localhost:8080/acceso-qr/"+codigoPropio.token(),java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(302,post(autonomo,propiaQr,"agendaId="+autoSegundo.getId()+"&token="+enlacePropio,"/alumno/inscripciones").statusCode());
        assertEquals(2,entradasSesion.findByInscripcionIdOrderByEntradaDesc(propiaAuto.getId()).size());
        assertEquals("QR",entradasSesion.findByInscripcionIdAndAgendaId(propiaAuto.getId(),autoSegundo.getId()).orElseThrow().getMetodo());
        assertEquals(200,post(autonomo,"/alumno/constancia/"+propiaAuto.getId(),"","/alumno/inscripciones").statusCode());
    }
}

