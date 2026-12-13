package com.example.prueba.servicios;

import java.util.List;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.springframework.web.multipart.MultipartFile;
import com.example.prueba.modelos.Espacio;
import com.example.prueba.modelos.Evento;
import com.example.prueba.repositorios.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
// Valida espacios, capacidades y fotografías antes de guardar los cambios.
public class EspacioService {
    private final EspacioRepository repository;
    private final EventoRepository eventos;
    private final AgendaRepository agenda;

    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public EspacioService(EspacioRepository repository, EventoRepository eventos, AgendaRepository agenda) {
        this.repository = repository; this.eventos = eventos; this.agenda = agenda;
    }

    // Consulta los registros que coinciden con los filtros recibidos.
    public List<Espacio> listar(boolean activo, String nombre) {
        return repository.findByEstatusAndNombreContainingIgnoreCaseOrderByNombreAsc(activo, nombre.strip());
    }

    // Busca el registro por su ID; devuelve un error 404 si no existe.
    public Espacio buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
    }

    @Transactional
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public boolean guardar(Espacio datos) {
        return guardar(datos, null);
    }

    @Transactional
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public boolean guardar(Espacio datos, MultipartFile foto) {
        String nombre = datos.getNombre() == null ? "" : datos.getNombre().strip();
        if (nombre.isBlank() || nombre.length() > 150) throw new IllegalArgumentException("Escribe un nombre de hasta 150 caracteres.");
        if (datos.getCapacidad() == null || datos.getCapacidad() < 1) throw new IllegalArgumentException("La capacidad debe ser mayor que cero.");
        if (datos.getUbicacionFisica() == null || datos.getUbicacionFisica().isBlank() || datos.getUbicacionFisica().length() > 255)
            throw new IllegalArgumentException("Escribe una ubicación de hasta 255 caracteres.");
        if (!List.of("AULA", "AUDITORIO", "CANCHA", "LABORATORIO").contains(datos.getTipo())) throw new IllegalArgumentException("Tipo de espacio inválido.");
        if (!List.of("DISPONIBLE", "MANTENIMIENTO").contains(datos.getEstadoOperativo())) throw new IllegalArgumentException("Estado operativo inválido.");
        Espacio existente = repository.findByNombre(nombre).orElse(null);
        Espacio espacio;
        boolean reactivado = false;
        // Si no hay ID, se registra o se recupera una fila inactiva con los mismos datos.
        if (datos.getId() == null) {
            if (existente != null && existente.isEstatus()) throw new IllegalArgumentException("Ya existe un espacio activo con ese nombre.");
            espacio = existente == null ? new Espacio() : existente;
            reactivado = existente != null;
        } else {
            espacio = repository.bloquear(datos.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            if (!espacio.isEstatus()) throw new IllegalArgumentException("Reactiva el espacio antes de editarlo.");
            if (existente != null && !existente.getId().equals(espacio.getId())) throw new IllegalArgumentException("El nombre pertenece a otro espacio.");
        }
        if (espacio.getId() != null) {
            for (Evento evento : eventos.findByEspacioIdAndEstatusTrue(espacio.getId())) {
                if (evento.getCupoMaximo() > datos.getCapacidad()) throw new IllegalArgumentException("La capacidad es menor que el cupo de un evento activo.");
            }
            if ("MANTENIMIENTO".equals(datos.getEstadoOperativo()) && agenda.existsByEspacioIdAndEstatusTrue(espacio.getId()))
                throw new IllegalArgumentException("Libera las reservas activas antes de poner el espacio en mantenimiento.");
        }
        espacio.setNombre(nombre); espacio.setTipo(datos.getTipo()); espacio.setCapacidad(datos.getCapacidad());
        if (foto != null && !foto.isEmpty()) espacio.setFotoLugar(leerFoto(foto));
        espacio.setEsAlAireLibre(datos.isEsAlAireLibre());
        espacio.setUbicacionFisica(datos.getUbicacionFisica().strip()); espacio.setEstadoOperativo(datos.getEstadoOperativo());
        espacio.setEstatus(true); repository.saveAndFlush(espacio);
        return reactivado;
    }

    // Comprueba el archivo recibido y convierte la imagen a PNG para guardarla en la base.
    private byte[] leerFoto(MultipartFile foto) {
        if (foto.getSize() > 1024 * 1024) throw new IllegalArgumentException("La foto debe pesar máximo 1 MB.");
        try {
            byte[] bytes = foto.getBytes();
            boolean png = bytes.length > 8 && bytes[0] == (byte) 137 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71;
            boolean jpg = bytes.length > 3 && bytes[0] == (byte) 255 && bytes[1] == (byte) 216;
            if (!png && !jpg) throw new IllegalArgumentException("Selecciona una foto JPG o PNG.");
            BufferedImage imagen = ImageIO.read(new ByteArrayInputStream(bytes));
            if (imagen == null || (long) imagen.getWidth() * imagen.getHeight() > 20000000)
                throw new IllegalArgumentException("La foto no es válida o es demasiado grande.");
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            ImageIO.write(imagen, "png", salida);
            return salida.toByteArray();
        } catch (IOException ex) {
            throw new IllegalArgumentException("No se pudo leer la foto.");
        }
    }

    @Transactional
    // Cambia el estado activo sin borrar la fila y comprueba sus dependencias.
    public void cambiarEstatus(Long id, boolean activo) {
        Espacio espacio = repository.bloquear(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!activo && (eventos.existsByEspacioIdAndEstatusTrue(id) || agenda.existsByEspacioIdAndEstatusTrue(id)))
            throw new IllegalArgumentException("El espacio tiene eventos o reservas activos. Resuélvelos antes de desactivarlo.");
        espacio.setEstatus(activo); repository.save(espacio);
    }
}
