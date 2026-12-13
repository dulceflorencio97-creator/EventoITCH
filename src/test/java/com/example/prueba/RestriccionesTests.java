package com.example.prueba;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.example.prueba.servicios.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:restricciones;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop"})
class RestriccionesTests {
    @MockitoBean Clock reloj;
    @Autowired AgendaService agenda;
    @Autowired AgendaRepository reservas;
    @Autowired EventoRepository eventos;
    @Autowired EventoService servicioEventos;
    @Autowired CategoriaRepository categorias;
    @Autowired EspacioRepository espacios;
    @Autowired DiaHabilitadoRepository dias;
    @Autowired ParticipacionService inscripciones;
    @Autowired AccesoEventoService acceso;
    @Autowired AsistenciaSesionService asistencia;
    @Autowired HorarioService horario;
    @Autowired AsistenciaSesionRepository registros;
    @Autowired AsistenciaRepository resumen;
    @Autowired InscripcionRepository inscritos;
    @Autowired NotificacionRepository avisos;
    @Autowired ConstanciaRepository constancias;
    @Autowired CodigoQrRepository codigos;
    @BeforeEach void iniciar() {
        when(reloj.getZone()).thenReturn(ZoneId.of("America/Mexico_City")); hora("2026-12-07T09:00");
        constancias.deleteAll(); codigos.deleteAll(); registros.deleteAll(); resumen.deleteAll(); avisos.deleteAll(); inscritos.deleteAll(); reservas.deleteAll(); eventos.deleteAll(); espacios.deleteAll(); categorias.deleteAll(); dias.deleteAll();
    }
    void hora(String fecha) { when(reloj.instant()).thenReturn(LocalDateTime.parse(fecha).atZone(ZoneId.of("America/Mexico_City")).toInstant()); }
    Evento evento(String nombre) {
        Categoria c=new Categoria(); c.setNombre("Categoría "+nombre); categorias.save(c);
        Espacio e=new Espacio(); e.setNombre("Aula "+nombre); e.setCapacidad(20); e.setUbicacionFisica("Edificio A"); espacios.save(e);
        Evento v=new Evento(); v.setTitulo(nombre); v.setDescripcion("Prueba"); v.setCategoria(c); v.setEspacio(e); v.setOrganizador("Docente"); v.setCupoMaximo(10); return eventos.save(v);
    }
    Agenda sesion(Evento evento,String fecha,String inicio,String fin) {
        Agenda a=new Agenda(); a.setEvento(evento); a.setFecha(LocalDate.parse(fecha)); a.setHoraInicio(LocalTime.parse(inicio)); a.setHoraFin(LocalTime.parse(fin)); return a;
    }
    @Test void nombresDeEventoUnicosEnCualquierEspacioInclusoInactivos() {
        Evento primero = evento("Clausura 2026");
        Evento otro = evento("Clausura 2027");
        Evento copia = new Evento(); copia.setTitulo("  clausura   2026  "); copia.setDescripcion("Otra edición");
        copia.setCategoria(otro.getCategoria()); copia.setEspacio(otro.getEspacio()); copia.setOrganizador("Admin"); copia.setCupoMaximo(10);
        assertThrows(IllegalArgumentException.class, () -> servicioEventos.guardar(copia));
        primero.setDescripcion("Descripción actualizada");
        assertDoesNotThrow(() -> servicioEventos.guardar(primero));
        otro.setTitulo("Clausura 2026");
        assertThrows(IllegalArgumentException.class, () -> servicioEventos.guardar(otro));
        servicioEventos.cambiarEstatus(primero.getId(),false);
        assertThrows(IllegalArgumentException.class, () -> servicioEventos.guardar(copia));
        copia.setTitulo("Clausura 2028");
        assertDoesNotThrow(() -> servicioEventos.guardar(copia));
        assertEquals(3,eventos.count());
        copia.setTitulo("Clausura 2026");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> eventos.saveAndFlush(copia));
    }

    @Test void rechazaPasadoYFinDeSemanaYAdmiteExcepcion() {
        Evento e=evento("Calendario");
        assertThrows(IllegalArgumentException.class,()->agenda.guardar(sesion(e,"2026-12-06","10:00","11:00")));
        assertThrows(IllegalArgumentException.class,()->agenda.guardar(sesion(e,"2026-12-07","08:00","09:00")));
        assertThrows(IllegalArgumentException.class,()->agenda.guardar(sesion(e,"2026-12-12","10:00","11:00")));
        DiaHabilitado d=new DiaHabilitado(); d.setFecha(LocalDate.parse("2026-12-12")); d.setMotivo("Actividad especial"); dias.save(d);
        agenda.guardar(sesion(e,"2026-12-12","10:00","11:00")); assertEquals(1,reservas.count());
    }
    @Test void asistenciaAbreTreintaMinutosAntesYCierraAlFinal() {
        Evento e=evento("Horario"); agenda.guardar(sesion(e,"2026-12-07","10:00","11:00"));
        var i=inscripciones.inscribir(e.getId(),"001","Ana","");
        hora("2026-12-07T09:29"); assertThrows(IllegalArgumentException.class,()->acceso.asistirManual(e.getId(),i.getId()));
        hora("2026-12-07T09:30"); acceso.asistirManual(e.getId(),i.getId()); assertEquals(1,registros.count());
        assertThrows(IllegalArgumentException.class,()->acceso.asistirManual(e.getId(),i.getId()));
        hora("2026-12-07T11:00"); assertThrows(IllegalArgumentException.class,()->acceso.asistirManual(e.getId(),i.getId()));
        hora("2026-12-08T10:00"); assertThrows(IllegalArgumentException.class,()->acceso.asistirManual(e.getId(),i.getId()));
    }
    @Test void porcentajePorSesionesYCorreccionHistorica() {
        Evento e=evento("Constancia"); e.setPorcentajeAsistencia(80); eventos.save(e);
        for(int dia=7;dia<=11;dia++) agenda.guardar(sesion(e,"2026-12-"+String.format("%02d",dia),"10:00","11:00"));
        var i=inscripciones.inscribir(e.getId(),"002","Bruno",""); var lista=reservas.findAll();
        hora("2026-12-11T12:00");
        for(int n=0;n<4;n++) asistencia.corregir(i,lista.get(n),true);
        assertEquals(80,asistencia.porcentaje(i)); assertTrue(acceso.constancia(e.getId(),i.getId()).length>1000);
        e.setPorcentajeAsistencia(90); eventos.save(e); assertThrows(IllegalArgumentException.class,()->acceso.constancia(e.getId(),i.getId()));
        asistencia.corregir(i,lista.get(4),true); assertEquals(100,asistencia.porcentaje(i));
        assertTrue(acceso.constancia(e.getId(),i.getId()).length>1000);
        asistencia.corregir(i,lista.get(0),false); assertEquals(80,asistencia.porcentaje(i)); assertEquals(5,asistencia.historial(i.getId()).size());
        assertThrows(IllegalArgumentException.class,()->acceso.constancia(e.getId(),i.getId()));
    }
    @Test void noInscribeDosEventosSimultaneosNiPorReprogramacion() {
        Evento a=evento("Primero"), b=evento("Segundo");
        agenda.guardar(sesion(a,"2026-12-07","10:00","11:00")); agenda.guardar(sesion(b,"2026-12-07","10:30","11:30"));
        var primera=inscripciones.inscribir(a.getId(),"003","Carla","");
        assertThrows(IllegalArgumentException.class,()->inscripciones.inscribir(b.getId(),"003","Carla",""));
        inscripciones.cancelar(a.getId(),primera.getId()); inscripciones.inscribir(b.getId(),"003","Carla","");
        Evento c=evento("Tercero"); agenda.guardar(sesion(c,"2026-12-07","12:00","13:00"));
        inscripciones.inscribir(c.getId(),"003","Carla","");
        var editar=reservas.findAll().stream().filter(a2 -> a2.getEvento().getId().equals(c.getId())).findFirst().orElseThrow();
        editar.setHoraInicio(LocalTime.of(10,0)); editar.setHoraFin(LocalTime.of(11,0));
        assertThrows(IllegalArgumentException.class,()->agenda.guardar(editar));
    }
    @Test void lugarAlternativoConservaElLugarOriginalDelEvento() {
        Evento a=evento("Lugar"), b=evento("Alternativo");
        Agenda primera=sesion(a,"2026-12-07","10:00","11:00"); agenda.guardar(primera);
        Agenda segunda=sesion(b,"2026-12-07","10:00","11:00"); segunda.setEspacio(a.getEspacio());
        assertThrows(IllegalArgumentException.class,()->agenda.guardar(segunda));
        segunda.setEspacio(b.getEspacio()); agenda.guardar(segunda);
        assertEquals(b.getEspacio().getId(),reservas.findAll().stream().filter(s->s.getEvento().getId().equals(b.getId())).findFirst().orElseThrow().getEspacio().getId());
        assertEquals(a.getEspacio().getId(),eventos.findById(a.getId()).orElseThrow().getEspacio().getId());
    }
    @Test void calculaAsistenciasPorDiasDistintos() {
        Evento e=evento("Varios horarios"); e.setPorcentajeAsistencia(80); eventos.save(e);
        agenda.guardar(sesion(e,"2026-12-07","10:00","11:00"));
        agenda.guardar(sesion(e,"2026-12-07","14:00","15:00"));
        var i=inscripciones.inscribir(e.getId(),"DIAS01","Alumno por días","");
        assertEquals(1,asistencia.resumenDias(i).programados());
        assertEquals(1,asistencia.resumenDias(i).necesarios());
        agenda.guardar(sesion(e,"2026-12-08","10:00","11:00"));
        assertEquals(2,asistencia.resumenDias(i).programados());
        assertEquals(2,asistencia.resumenDias(i).necesarios());
        hora("2026-12-07T10:00"); acceso.asistirManual(e.getId(),i.getId());
        assertEquals(50,asistencia.porcentaje(i));
        hora("2026-12-07T14:00"); assertThrows(IllegalArgumentException.class,()->acceso.asistirManual(e.getId(),i.getId()));
        assertEquals(1,asistencia.resumenDias(i).asistidos());
        hora("2026-12-08T10:00"); acceso.asistirManual(e.getId(),i.getId());
        assertEquals(100,asistencia.porcentaje(i));
    }
    @Test void inicioSoloIncluyeSesionesVigentes() {
        Evento e=evento("Público"); agenda.guardar(sesion(e,"2026-12-07","10:00","11:00"));
        assertEquals(1,horario.vigentes().size()); hora("2026-12-07T11:00"); assertTrue(horario.vigentes().isEmpty());
    }
}
