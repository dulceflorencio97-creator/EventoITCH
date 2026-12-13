package com.example.prueba.categorias;

import com.example.prueba.servicios.CategoriaService;
import com.example.prueba.repositorios.CategoriaRepository;

import com.example.prueba.modelos.*;
import com.example.prueba.servicios.*;
import com.example.prueba.repositorios.*;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalTime;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:categorias_web;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"
})
@org.springframework.context.annotation.Import(com.example.prueba.SinSeguridadPruebas.class)
class CategoriasIntegrationTests {
    @org.springframework.test.context.bean.override.mockito.MockitoBean java.time.Clock reloj;
    @Autowired AsistenciaSesionRepository asistenciasSesion;
    @Autowired CategoriaService service;
    @Autowired CategoriaRepository repository;
    @Autowired InscripcionRepository inscripciones;
    @Autowired com.example.prueba.servicios.ParticipacionService participacion;
    @Autowired AsistenciaRepository asistencias;
    @Autowired CodigoQrRepository codigos;
    @Autowired ConstanciaRepository constancias;
    @Autowired NotificacionRepository notificaciones;
    @Autowired EspacioService espacios;
    @Autowired EventoService eventos;
    @Autowired AgendaService agenda;
    @Autowired AgendaRepository agendaRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired EspacioRepository espacioRepository;
    @Value("${local.server.port}") int port;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach void limpiar() {
        org.mockito.Mockito.when(reloj.getZone()).thenReturn(java.time.ZoneId.of("America/Mexico_City"));
        org.mockito.Mockito.when(reloj.instant()).thenReturn(java.time.Instant.parse("2026-11-02T16:00:00Z"));
        asistenciasSesion.deleteAll();
        constancias.deleteAll(); asistencias.deleteAll(); codigos.deleteAll(); notificaciones.deleteAll(); inscripciones.deleteAll(); agendaRepository.deleteAll(); eventoRepository.deleteAll(); espacioRepository.deleteAll(); repository.deleteAll();
    }

    @Test void bajaYReactivacionConservanLaFila() {
        assertFalse(service.guardar(null, "Académico", "Original", "#2563eb"));
        Long id = service.listar(true).get(0).getId();
        service.cambiarEstatus(id, false);
        assertTrue(service.listar(true).isEmpty());
        assertEquals(1, service.listar(false).size());
        assertTrue(service.guardar(null, "Académico", "Actualizada", "#aabbcc"));
        assertEquals(1, repository.count());
        assertEquals(id, service.listar(true).get(0).getId());
        assertEquals("Actualizada", service.buscar(id).getDescripcion());
        assertEquals("#AABBCC", service.buscar(id).getColorIdentificador());
    }

    @Test void rechazaDuplicadosYDatosInvalidos() {
        service.guardar(null, "Cultural", "", "#123456");
        assertThrows(IllegalArgumentException.class, () -> service.guardar(null, "Cultural", "", "#123456"));
        assertThrows(IllegalArgumentException.class, () -> service.guardar(null, "  ", "", "#123456"));
        assertThrows(IllegalArgumentException.class, () -> service.guardar(null, "Otro", "", "red"));
        service.guardar(null, "Deportivo", "", "#123456");
        Long id = repository.findByNombre("Deportivo").orElseThrow().getId();
        assertThrows(IllegalArgumentException.class, () -> service.guardar(id, "Cultural", "", "#123456"));
    }

    @Test void flujoWebRenderizaFormulariosYModificaCategorias() throws Exception {
        assertEquals(200, get("/categorias").statusCode());
        assertTrue(get("/categorias/nueva").body().contains("Nueva categoría"));
        String nombre = URLEncoder.encode("Académico", StandardCharsets.UTF_8);
        assertEquals(302, post("/categorias/guardar", "nombre=" + nombre + "&descripcion=Prueba&colorIdentificador=%232563EB").statusCode());
        Long id = repository.findByNombre("Académico").orElseThrow().getId();
        assertTrue(get("/categorias").body().contains("Académico"));
        assertEquals(200, get("/categorias/" + id + "/editar").statusCode());
        assertEquals(302, post("/categorias/guardar", "id=" + id + "&nombre=" + nombre + "&descripcion=Editada&colorIdentificador=%23AABBCC").statusCode());
        assertEquals("Editada", service.buscar(id).getDescripcion());
        assertEquals(302, post("/categorias/" + id + "/desactivar", "").statusCode());
        assertFalse(service.buscar(id).isEstatus());
        assertTrue(get("/categorias?inactivas=true").body().contains("Académico"));
        assertEquals(302, post("/categorias/" + id + "/reactivar", "").statusCode());
        assertTrue(service.buscar(id).isEstatus());
        assertEquals(404, get("/categorias/999999/editar").statusCode());
        assertTrue(post("/categorias/guardar", "nombre=&colorIdentificador=%232563EB").body().contains("El nombre es obligatorio"));
    }


    private Evento prepararEvento(String titulo, String lugar) {
        if (repository.findByNombre("Académico").isEmpty()) service.guardar(null, "Académico", "", "#2563EB");
        Espacio espacio = espacioRepository.findByNombre(lugar).orElse(null);
        if (espacio == null) {
            espacio = new Espacio(); espacio.setNombre(lugar); espacio.setCapacidad(50);
            espacio.setUbicacionFisica("Edificio A"); espacios.guardar(espacio);
            espacio = espacioRepository.findByNombre(lugar).orElseThrow();
        }
        Evento evento = new Evento(); evento.setTitulo(titulo); evento.setDescripcion("Descripción del evento");
        evento.setCategoria(repository.findByNombre("Académico").orElseThrow()); evento.setEspacio(espacio);
        evento.setOrganizador("Docente"); evento.setCupoMaximo(30); eventos.guardar(evento);
        return eventoRepository.findByTituloAndEspacioId(titulo, espacio.getId()).orElseThrow();
    }
    private Agenda reserva(Evento evento, String fecha, String inicio, String fin) {
        Agenda reserva = new Agenda(); reserva.setEvento(evento); reserva.setFecha(LocalDate.parse(fecha));
        reserva.setHoraInicio(LocalTime.parse(inicio)); reserva.setHoraFin(LocalTime.parse(fin)); return reserva;
    }

    @Test void eventosBuscanPorIdNombreYLugarYValidanDependencias() {
        Evento evento = prepararEvento("Feria tecnológica", "Auditorio");
        assertEquals(1, eventos.listar(true, evento.getId(), "tecnol", "Edificio").size());
        assertTrue(eventos.listar(true, null, "inexistente", "").isEmpty());
        assertTrue(eventos.listar(true, null, "", "Cancha").isEmpty());
        assertEquals(1, service.listar(true, evento.getCategoria().getId(), "Acad").size());
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstatus(evento.getCategoria().getId(), false));
        assertThrows(IllegalArgumentException.class, () -> espacios.cambiarEstatus(evento.getEspacio().getId(), false));
        evento.setCupoMaximo(51);
        assertThrows(IllegalArgumentException.class, () -> eventos.guardar(evento));
        evento.setCupoMaximo(40); evento.setDescripcion("Editada"); eventos.guardar(evento);
        assertEquals("Editada", eventos.buscar(evento.getId()).getDescripcion());
        eventos.cambiarEstatus(evento.getId(), false);
        assertTrue(eventos.listar(true, null, "", "").isEmpty());
        Evento datos = new Evento(); datos.setTitulo(evento.getTitulo()); datos.setDescripcion("Reactivado");
        datos.setCategoria(evento.getCategoria()); datos.setEspacio(evento.getEspacio()); datos.setOrganizador("Docente"); datos.setCupoMaximo(30);
        // El nombre queda reservado aunque el evento esté inactivo: no se puede crear otro igual.
        assertThrows(IllegalArgumentException.class, () -> eventos.guardar(datos));
        // Para usarlo de nuevo se reactiva el evento original.
        eventos.cambiarEstatus(evento.getId(), true);
        assertEquals(1, eventoRepository.count());
        assertTrue(eventos.buscar(evento.getId()).isEstatus());
    }

    @Test void agendaEvitaTraslapesPermiteContiguosYRevalidaAlReactivar() {
        Evento evento = prepararEvento("Conferencia", "Auditorio");
        agenda.guardar(reserva(evento, "2026-11-03", "10:00", "11:00"));
        Agenda primera = agendaRepository.findAll().get(0);
        assertThrows(IllegalArgumentException.class, () -> agenda.guardar(reserva(evento, "2026-11-03", "10:30", "11:30")));
        agenda.guardar(reserva(evento, "2026-11-03", "11:00", "12:00"));
        primera.setHoraInicio(LocalTime.of(9, 0)); agenda.guardar(primera);
        assertEquals(LocalTime.of(9, 0), agenda.buscar(primera.getId()).getHoraInicio());
        assertThrows(IllegalArgumentException.class, () -> eventos.cambiarEstatus(evento.getId(), false));
        agenda.cambiarEstatus(primera.getId(), false);
        agenda.guardar(reserva(evento, "2026-11-03", "09:30", "10:30"));
        assertThrows(IllegalArgumentException.class, () -> agenda.cambiarEstatus(primera.getId(), true));
        assertFalse(agenda.buscar(primera.getId()).isEstatus());
        assertThrows(IllegalArgumentException.class, () -> agenda.guardar(reserva(evento, "2026-11-04", "12:00", "11:00")));
    }

    @Test void agendaFiltraFechasHorasYNombreDelEventoOEspacio() {
        Evento evento = prepararEvento("Taller de Java", "Laboratorio");
        agenda.guardar(reserva(evento, "2026-11-03", "10:00", "11:00"));
        agenda.guardar(reserva(evento, "2026-11-04", "14:00", "16:00"));
        assertEquals(1, agenda.listar(true, LocalDate.parse("2026-11-03"), null, null, null, null, null, "Java", "Labor").size());
        assertEquals(2, agenda.listar(true, null, LocalDate.parse("2026-11-03"), LocalDate.parse("2026-11-04"), null, null, null, "", "").size());
        assertEquals(1, agenda.listar(true, null, null, null, LocalTime.of(10,30), null, null, "", "").size());
        assertEquals(0, agenda.listar(true, null, null, null, LocalTime.of(11,0), null, null, "", "").size());
        assertEquals(1, agenda.listar(true, null, null, null, null, LocalTime.of(15,0), LocalTime.of(17,0), "", "").size());
        assertThrows(IllegalArgumentException.class, () -> agenda.listar(true, null, LocalDate.parse("2026-11-04"), LocalDate.parse("2026-11-03"), null, null, null, "", ""));
        assertThrows(IllegalArgumentException.class, () -> agenda.listar(true, null, null, null, null, LocalTime.of(17,0), LocalTime.of(15,0), "", ""));
    }

    @Test void flujoWebDelPrimerAvanceYDetalles() throws Exception {
        service.guardar(null, "Académico", "", "#2563EB");
        Long categoriaId = repository.findByNombre("Académico").orElseThrow().getId();
        assertTrue(get("/categoria/listarcategoria?id=" + categoriaId).body().contains("Académico"));
        assertTrue(get("/categoria/listarcategoria?nombre=sinresultado").body().contains("No hay resultados"));
        assertEquals(200, get("/espacio/crearespacio").statusCode());
        assertEquals(302, post("/espacio/guardar", "nombre=Auditorio&tipo=AUDITORIO&capacidad=50&ubicacionFisica=Edificio+A&estadoOperativo=DISPONIBLE").statusCode());
        Long espacioId = espacioRepository.findByNombre("Auditorio").orElseThrow().getId();
        assertTrue(get("/espacio/listarespacio?nombre=Aud").body().contains("Auditorio"));
        assertEquals(200, get("/espacio/editar/" + espacioId).statusCode());
        assertTrue(get("/espacio/detalle/" + espacioId).body().contains("Edificio A"));
        assertTrue(get("/categoria/detalle/" + categoriaId).body().contains("Académico"));
        assertEquals(404, get("/espacio/detalle/999999").statusCode());
        assertEquals(404, get("/categoria/detalle/999999").statusCode());
        for (String ruta : List.of("/categoria/listarcategoria", "/espacio/listarespacio")) {
            String pagina = get(ruta).body();
            assertTrue(pagina.contains(">Ver</a>"));
            assertTrue(pagina.contains(">Editar</a>"));
            assertTrue(pagina.contains(">Eliminar</button>"));
        }
        assertEquals(200, get("/evento/creareventos").statusCode());
        String eventoBody = "titulo=Conferencia+web&descripcion=Prueba&categoria.id=" + categoriaId + "&espacio.id=" + espacioId + "&organizador=Docente&cupoMaximo=30&estado=PROGRAMADO";
        assertEquals(302, post("/evento/guardar", eventoBody).statusCode());
        Long eventoId = eventoRepository.findByTituloAndEspacioId("Conferencia web", espacioId).orElseThrow().getId();
        assertTrue(get("/evento/listarevento?id=" + eventoId + "&nombre=web&lugar=Aud").body().contains("Conferencia web"));
        assertEquals(200, get("/evento/editar/" + eventoId).statusCode());
        assertTrue(get("/evento/detalle/" + eventoId).body().contains("Docente"));
        assertEquals(200, get("/agenda/crearagenda").statusCode());
        assertEquals(302, post("/agenda/guardar", "evento.id=" + eventoId + "&fecha=2026-11-03&horaInicio=10:00&horaFin=11:00").statusCode());
        Long agendaId = agendaRepository.findAll().get(0).getId();
        String[] filtros = {"fecha=2026-11-03", "desde=2026-11-02&hasta=2026-11-04", "hora=10:30", "inicio=09:00&fin=10:30", "evento=web", "espacio=Aud"};
        for (String filtro : filtros) assertTrue(get("/agenda/listaragenda?" + filtro).body().contains("Conferencia web"), filtro);
        assertTrue(get("/agenda/listaragenda?fecha=2026-11-05").body().contains("No hay resultados"));
        assertEquals(200, get("/agenda/editar/" + agendaId).statusCode());
        assertTrue(get("/agenda/detalle/" + agendaId).body().contains("Auditorio"));
        assertEquals(404, get("/evento/detalle/999999").statusCode());
        assertEquals(404, get("/agenda/detalle/999999").statusCode());
        assertEquals(302, post("/agenda/eliminar/" + agendaId, "").statusCode());
        assertEquals(302, post("/agenda/reactivar/" + agendaId, "").statusCode());
        assertTrue(agenda.buscar(agendaId).isEstatus());
        assertEquals(302, post("/agenda/eliminar/" + agendaId, "").statusCode());
        assertEquals(302, post("/evento/eliminar/" + eventoId, "").statusCode());
        assertFalse(eventos.buscar(eventoId).isEstatus());
        assertEquals(302, post("/evento/reactivar/" + eventoId, "").statusCode());
        assertTrue(eventos.buscar(eventoId).isEstatus());
        assertEquals(302, post("/evento/eliminar/" + eventoId, "").statusCode());
        assertEquals(302, post("/espacio/eliminar/" + espacioId, "").statusCode());
        assertFalse(espacios.buscar(espacioId).isEstatus());
        assertEquals(302, post("/espacio/reactivar/" + espacioId, "").statusCode());
        assertTrue(espacios.buscar(espacioId).isEstatus());
    }


    @Test void fotoSeSubeSeConsultaYSeConservaAlEditar() throws Exception {
        ByteArrayOutputStream imagen = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", imagen);
        byte[] png = imagen.toByteArray();
        String limite = "FotoPrueba123";
        String campos = "";
        String[][] datos = {{"nombre", "Aula con foto"}, {"tipo", "AULA"}, {"capacidad", "20"},
            {"ubicacionFisica", "Edificio A"}, {"estadoOperativo", "DISPONIBLE"}};
        for (String[] dato : datos) {
            campos += "--" + limite + "\r\nContent-Disposition: form-data; name=\"" + dato[0] + "\"\r\n\r\n" + dato[1] + "\r\n";
        }
        String cabecera = campos + "--" + limite + "\r\nContent-Disposition: form-data; name=\"foto\"; filename=\"foto.png\"\r\nContent-Type: image/png\r\n\r\n";
        HttpRequest peticion = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/espacio/guardar"))
            .header("Content-Type", "multipart/form-data; boundary=" + limite)
            .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(cabecera.getBytes(StandardCharsets.UTF_8), png,
                ("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8)))).build();
        assertEquals(302, client.send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode());
        Long id = espacioRepository.findByNombre("Aula con foto").orElseThrow().getId();
        HttpResponse<byte[]> respuesta = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/espacio/foto/" + id)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, respuesta.statusCode());
        assertEquals("image/png", respuesta.headers().firstValue("content-type").orElseThrow());
        assertNotNull(ImageIO.read(new java.io.ByteArrayInputStream(respuesta.body())));
        byte[] guardada = espacios.buscar(id).getFotoLugar();
        assertEquals(302, post("/espacio/guardar", "id=" + id + "&nombre=Aula+con+foto&tipo=AULA&capacidad=25&ubicacionFisica=Edificio+A&estadoOperativo=DISPONIBLE").statusCode());
        assertArrayEquals(guardada, espacios.buscar(id).getFotoLugar());
        assertTrue(get("/espacio/listarespacio").body().contains("/espacio/foto/" + id));
        assertTrue(get("/espacio/crearespacio").body().contains("type=\"file\""));
        assertFalse(get("/espacio/crearespacio").body().contains("Referencia"));
        var falsa = new org.springframework.mock.web.MockMultipartFile("foto", "falsa.png", "image/png", "no es foto".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> espacios.guardar(espacios.buscar(id), falsa));
        assertArrayEquals(guardada, espacios.buscar(id).getFotoLugar());
    }

    @Test void listaDeEsperaQrConstanciaYNotificaciones() throws Exception {
        Evento evento = prepararEvento("Taller", "Aula");
        evento.setCupoMaximo(1);
        eventos.guardar(evento);
        Long id = evento.getId();
        var sesionPrueba=reserva(evento,"2026-11-02","10:00","11:00"); agenda.guardar(sesionPrueba);
        String ruta = "/participacion/" + id;
        assertEquals(302, post(ruta + "/inscribir", "matricula=001&estudiante=Ana&correo=ana%40example.invalid").statusCode());
        assertEquals(302, post(ruta + "/inscribir", "matricula=002&estudiante=Bruno").statusCode());
        assertEquals(302, post(ruta + "/inscribir", "matricula=003&estudiante=Carla").statusCode());
        var ana = inscripciones.findByEventoIdAndMatricula(id, "001").orElseThrow();
        var bruno = inscripciones.findByEventoIdAndMatricula(id, "002").orElseThrow();
        assertEquals("EN_LISTA_ESPERA", bruno.getEstado());
        assertEquals(302, post(ruta + "/cancelar/" + ana.getId(), "").statusCode());
        assertEquals("INSCRITO", inscripciones.findById(bruno.getId()).orElseThrow().getEstado());
        assertEquals("EN_LISTA_ESPERA", inscripciones.findByEventoIdAndMatricula(id, "003").orElseThrow().getEstado());
        assertTrue(notificaciones.findByInscripcionEventoIdOrderByFechaEnvioDesc(id).stream().anyMatch(n -> n.getTitulo().equals("Lugar disponible")));
        assertTrue(get("/evento/listarevento").body().contains("Iniciar sesión"));
        assertTrue(get("/notificaciones").body().contains("Lugar disponible"));
        var avisoMenu = notificaciones.findByInscripcionEventoIdOrderByFechaEnvioDesc(id).stream()
                .filter(n -> n.getTitulo().equals("Lugar disponible")).findFirst().orElseThrow();
        assertEquals(302, post("/notificaciones/leida/" + avisoMenu.getId(), "").statusCode());
        assertTrue(notificaciones.findById(avisoMenu.getId()).orElseThrow().isLeido());
        // Se deja sin leer para que la siguiente comprobación valide el aviso original.
        avisoMenu.setLeido(false);
        notificaciones.save(avisoMenu);
        assertEquals(400, post(ruta + "/constancia/" + bruno.getId(), "").statusCode());
        var pase = post(ruta + "/qr/" + bruno.getId(), "");
        assertEquals(200, pase.statusCode(), pase.body());
        assertTrue(pase.body().contains("data:image/png;base64,"));
        String token = java.util.regex.Pattern.compile("<p>([0-9a-f-]{36})</p>").matcher(pase.body())
                .results().findFirst().orElseThrow().group(1);
        String png = java.util.regex.Pattern.compile("data:image/png;base64,([A-Za-z0-9+/=]+)").matcher(pase.body())
                .results().findFirst().orElseThrow().group(1);
        var imagen = ImageIO.read(new java.io.ByteArrayInputStream(java.util.Base64.getDecoder().decode(png)));
        int ancho = imagen.getWidth(), alto = imagen.getHeight();
        var fuente = new com.google.zxing.RGBLuminanceSource(ancho, alto, imagen.getRGB(0, 0, ancho, alto, null, 0, ancho));
        var codigo = new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(fuente));
        // El QR guarda el enlace completo (…/acceso-qr/token) para que se pueda abrir con el teléfono.
        assertTrue(new com.google.zxing.qrcode.QRCodeReader().decode(codigo).getText().endsWith("/acceso-qr/" + token));
        assertEquals(302, post(ruta + "/asistencia/qr", "token=" + token).statusCode());
        assertEquals("QR", asistencias.findByInscripcionId(bruno.getId()).orElseThrow().getMetodoValidacion());
        assertEquals(302, post(ruta + "/asistencia/qr", "token=" + token).statusCode());
        assertEquals(1, asistencias.count());
        var pdf = post(ruta + "/constancia/" + bruno.getId(), "");
        assertEquals(200, pdf.statusCode());
        assertTrue(pdf.body().startsWith("%PDF"));
        String folio = constancias.findByInscripcionId(bruno.getId()).orElseThrow().getFolioUnico();
        assertEquals(200, post(ruta + "/constancia/" + bruno.getId(), "").statusCode());
        assertEquals(folio, constancias.findByInscripcionId(bruno.getId()).orElseThrow().getFolioUnico());
        assertFalse(get(ruta).body().contains(ruta + "/cancelar/" + bruno.getId() + "\""));
        assertThrows(IllegalArgumentException.class, () -> participacion.cancelar(id, bruno.getId()));
        assertEquals("INSCRITO", inscripciones.findById(bruno.getId()).orElseThrow().getEstado());
        assertTrue(asistencias.findByInscripcionId(bruno.getId()).orElseThrow().isAsistio());
        assertEquals("EN_LISTA_ESPERA", inscripciones.findByEventoIdAndMatricula(id, "003").orElseThrow().getEstado());
        assertTrue(notificaciones.findByInscripcionEventoIdOrderByFechaEnvioDesc(id).stream().anyMatch(aviso ->
                aviso.getInscripcion().getId().equals(bruno.getId()) && "Lugar disponible".equals(aviso.getTitulo())
                        && aviso.getMensaje().contains("Se liberó un asiento") && !aviso.isLeido()));
        evento.setCupoMaximo(2);
        eventos.guardar(evento);
        var carla = inscripciones.findByEventoIdAndMatricula(id, "003").orElseThrow();
        assertEquals("INSCRITO", carla.getEstado());
        assertEquals(302, post(ruta + "/asistencia/manual/" + carla.getId(), "").statusCode());
        assertEquals("MANUAL", asistencias.findByInscripcionId(carla.getId()).orElseThrow().getMetodoValidacion());
        agenda.cambiarEstatus(agendaRepository.findAll().get(0).getId(),false); evento.setEstado("CANCELADO");
        eventos.guardar(evento);
        assertTrue(notificaciones.findByInscripcionEventoIdOrderByFechaEnvioDesc(id).stream().anyMatch(n -> n.getTitulo().equals("Evento cancelado")));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> post(String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}


