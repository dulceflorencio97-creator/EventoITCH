package com.example.prueba.servicios;

import java.util.List;
import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
// Valida los datos del evento y comprueba la categoría y el espacio seleccionados.
public class EventoService {
    private final EventoRepository repository;
    private final CategoriaRepository categorias;
    private final EspacioRepository espacios;
    private final AgendaRepository agenda;
    private final ParticipacionService participacion;
    private final InscripcionRepository inscripciones;
    private final UsuarioRepository usuarios;
    private final PermisosEventoService permisos;

    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public EventoService(EventoRepository repository, CategoriaRepository categorias, EspacioRepository espacios, AgendaRepository agenda,
                         ParticipacionService participacion, InscripcionRepository inscripciones, UsuarioRepository usuarios, PermisosEventoService permisos) {
        this.repository = repository; this.categorias = categorias; this.espacios = espacios; this.agenda = agenda;
        this.participacion = participacion; this.inscripciones = inscripciones; this.usuarios = usuarios; this.permisos = permisos;
    }
    // Consulta los registros que coinciden con los filtros recibidos.
    public List<Evento> listar(boolean activo, Long id, String nombre, String lugar) {
        return repository.buscar(activo, id, nombre.strip(), lugar.strip()).stream().filter(permisos::puedeVer).toList();
    }
    // Busca el registro por su ID; devuelve un error 404 si no existe.
    public Evento buscar(Long id) {
        Evento evento = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento no encontrado")); permisos.comprobar(evento); return evento;
    }
    public record Periodo(java.time.LocalDate desde, java.time.LocalDate hasta) {}
    public Periodo periodo(Long id) {
        buscar(id);
        var fechas = agenda.findAll().stream().filter(a -> a.getEvento().getId().equals(id)
            && a.isEstatus() && "RESERVADO".equals(a.getEstadoDisponibilidad())).map(Agenda::getFecha).sorted().toList();
        return fechas.isEmpty() ? null : new Periodo(fechas.get(0), fechas.get(fechas.size()-1));
    }
    // Obtiene las categorías activas que pueden asignarse a un evento.
    public List<Categoria> categorias() { return categorias.findByEstatusOrderByNombreAsc(true); }
    // Obtiene los espacios activos que pueden seleccionarse.
    public List<Espacio> espacios() { return espacios.findByEstatusOrderByNombreAsc(true); }

    public List<Usuario> organizadores() { return usuarios.findAllByOrderByNombreAsc().stream().filter(u -> u.isEstatus() && u.getTipoUsuario().isEstatus() && List.of("ADMINISTRADOR","ORGANIZADOR").contains(u.getTipoUsuario().getNombre())).toList(); }

    @Transactional
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public boolean guardar(Evento datos) {
        if (datos.getId()!=null) permisos.comprobar(buscar(datos.getId()));
        if (permisos.esOrganizador()) datos.setOrganizadorUsuario(permisos.actual());
        // La maestra pidió solo tres opciones para la constancia: 100%, 90% u 80%.
        if (!List.of(100, 90, 80).contains(datos.getPorcentajeAsistencia()))
            throw new IllegalArgumentException("El porcentaje de asistencia debe ser 100%, 90% u 80%.");
        String titulo = datos.getTitulo() == null ? "" : datos.getTitulo().strip().replaceAll("(?U)\\s+", " ");
        if (titulo.isBlank() || titulo.length() > 200) throw new IllegalArgumentException("Escribe un título de hasta 200 caracteres.");
        if (repository.existsByTituloIgnoreCaseAndIdNot(titulo, datos.getId() == null ? -1L : datos.getId()))
            throw new IllegalArgumentException("Ya existe un evento con ese nombre, incluso si está inactivo. Usa un nombre diferente, por ejemplo agregando el año.");
        if (datos.getDescripcion() == null || datos.getDescripcion().isBlank() || datos.getDescripcion().length() > 5000)
            throw new IllegalArgumentException("Escribe una descripción de hasta 5000 caracteres.");
        if (datos.getOrganizador() == null || datos.getOrganizador().isBlank() || datos.getOrganizador().length() > 150)
            throw new IllegalArgumentException("Escribe el nombre del organizador, máximo 150 caracteres.");
        if (datos.getCupoMaximo() == null || datos.getCupoMaximo() < 1) throw new IllegalArgumentException("El cupo debe ser mayor que cero.");
        if (!List.of("PROGRAMADO", "EN_RIESGO", "MANTENIDO", "REPROGRAMADO", "CAMBIO_UBICACION", "CANCELADO", "FINALIZADO").contains(datos.getEstado()))
            throw new IllegalArgumentException("Estado de evento inválido.");
        if (datos.getCategoria() == null || datos.getCategoria().getId() == null || datos.getEspacio() == null || datos.getEspacio().getId() == null)
            throw new IllegalArgumentException("Selecciona categoría y espacio.");
        Evento editado = datos.getId() == null ? null : participacion.bloquearEvento(datos.getId());
        Categoria categoria = categorias.findById(datos.getCategoria().getId()).orElseThrow(() -> new IllegalArgumentException("Categoría inexistente."));
        // El bloqueo evita que otra solicitud reserve este espacio al mismo tiempo.
        Espacio espacio = espacios.bloquear(datos.getEspacio().getId()).orElseThrow(() -> new IllegalArgumentException("Espacio inexistente."));
        validarLugar(categoria, espacio, datos.getCupoMaximo());
        Evento evento;
        boolean reactivado = false;
        // Los nombres permanecen reservados aunque el evento esté inactivo.
        if (datos.getId() == null) {
            evento = new Evento();
        } else {
            evento = editado;
            if (!evento.isEstatus()) throw new IllegalArgumentException("Reactiva el evento antes de editarlo.");
        }
        if (evento.getId()!=null) permisos.comprobar(evento);
        if (evento.getId() != null && agenda.existsByEventoIdAndEstatusTrue(evento.getId())) {
            if (!evento.getEspacio().getId().equals(espacio.getId()) || List.of("CANCELADO", "FINALIZADO").contains(datos.getEstado()))
                throw new IllegalArgumentException("Libera primero las reservas activas para cambiar de espacio, cancelar o finalizar.");
        }
        if (evento.getId() != null && datos.getCupoMaximo() < inscripciones.countByEventoIdAndEstado(evento.getId(), ParticipacionService.INSCRITO))
            throw new IllegalArgumentException("El cupo no puede ser menor que el número de inscritos.");
        boolean cancelado = "CANCELADO".equals(datos.getEstado());
        boolean cambio = evento.getId() != null && (!titulo.equals(evento.getTitulo())
                || !espacio.getId().equals(evento.getEspacio().getId()) || !datos.getEstado().equals(evento.getEstado()));
        evento.setTitulo(titulo); evento.setDescripcion(datos.getDescripcion().strip()); evento.setOrganizador(datos.getOrganizador().strip());
        evento.setCategoria(categoria); evento.setEspacio(espacio); evento.setCupoMaximo(datos.getCupoMaximo());
        evento.setPorcentajeAsistencia(datos.getPorcentajeAsistencia()); evento.setEsAlAireLibre(datos.isEsAlAireLibre()); evento.setEstado(datos.getEstado()); evento.setEstatus(true);
        Usuario organizadorCuenta = null;
        if (datos.getOrganizadorUsuario() != null && datos.getOrganizadorUsuario().getId() != null) {
            organizadorCuenta = usuarios.findById(datos.getOrganizadorUsuario().getId()).orElseThrow(() -> new IllegalArgumentException("Organizador inexistente."));
            if (!organizadores().stream().anyMatch(u -> u.getId().equals(datos.getOrganizadorUsuario().getId()))) throw new IllegalArgumentException("Selecciona una cuenta de organizador activa.");
        }
        evento.setOrganizadorUsuario(organizadorCuenta);
        repository.saveAndFlush(evento);
        datos.setId(evento.getId());
        if (cambio && cancelado)
            participacion.avisarEvento(evento.getId(), "Evento cancelado", "Se canceló " + titulo + ".");
        else if (cambio)
            participacion.avisarEvento(evento.getId(), "Cambio en el evento", "Consulta los datos actualizados de " + titulo + ".");
        if (!cancelado && !"FINALIZADO".equals(evento.getEstado())) participacion.promover(evento);
        return reactivado;
    }
    // Comprueba que la categoría y el espacio estén activos y que el cupo sea válido.
    private void validarLugar(Categoria categoria, Espacio espacio, int cupo) {
        if (!categoria.isEstatus() || !espacio.isEstatus()) throw new IllegalArgumentException("La categoría y el espacio deben estar activos.");
        if (!"DISPONIBLE".equals(espacio.getEstadoOperativo())) throw new IllegalArgumentException("El espacio está en mantenimiento.");
        if (cupo > espacio.getCapacidad()) throw new IllegalArgumentException("El cupo supera la capacidad del espacio.");
    }


    @Transactional
    // Cambia el estado activo sin borrar la fila y comprueba sus dependencias.
    public void cambiarEstatus(Long id, boolean activo) {
        Evento evento = participacion.bloquearEvento(id); permisos.comprobar(evento);
        // El bloqueo evita que otra solicitud reserve este espacio al mismo tiempo.
        Espacio espacio = espacios.bloquear(evento.getEspacio().getId()).orElseThrow();
        if (!activo && agenda.existsByEventoIdAndEstatusTrue(id)) throw new IllegalArgumentException("Libera las reservas activas antes de desactivar el evento.");
        if (activo) validarLugar(evento.getCategoria(), espacio, evento.getCupoMaximo());
        if (!activo && evento.isEstatus())
            participacion.avisarEvento(id, "Evento desactivado", "El evento " + evento.getTitulo() + " ya no está disponible.");
        evento.setEstatus(activo); repository.save(evento);
        if (activo && !List.of("FINALIZADO", "CANCELADO").contains(evento.getEstado())) participacion.promover(evento);
    }
}
