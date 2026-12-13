package com.example.prueba.servicios;

import com.example.prueba.modelos.Categoria;
import com.example.prueba.repositorios.CategoriaRepository;
import com.example.prueba.repositorios.EventoRepository;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
// Valida y guarda categorías, incluyendo su baja lógica y reactivación.
public class CategoriaService {
    private final CategoriaRepository repository;

    private final EventoRepository eventos;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public CategoriaService(CategoriaRepository repository, EventoRepository eventos) {
        this.repository = repository; this.eventos = eventos;
    }

    // Consulta los registros que coinciden con los filtros recibidos.
    public List<Categoria> listar(boolean activo, Long id, String nombre) {
        List<Categoria> resultados = repository.findByEstatusAndNombreContainingIgnoreCaseOrderByNombreAsc(activo, nombre.strip());
        if (id != null) resultados.removeIf(categoria -> !categoria.getId().equals(id));
        return resultados;
    }

    // Consulta los registros que coinciden con los filtros recibidos.
    public List<Categoria> listar(boolean activas) {
        return repository.findByEstatusOrderByNombreAsc(activas);
    }

    // Busca el registro por su ID; devuelve un error 404 si no existe.
    public Categoria buscar(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría no encontrada"));
    }

    @Transactional
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public boolean guardar(Long id, String nombre, String descripcion, String color) {
        nombre = nombre == null ? "" : nombre.strip();
        descripcion = descripcion == null ? "" : descripcion.strip();
        if (nombre.isBlank() || nombre.length() > 100)
            throw new IllegalArgumentException("El nombre es obligatorio y admite hasta 100 caracteres.");
        if (descripcion.length() > 5000)
            throw new IllegalArgumentException("La descripción admite hasta 5000 caracteres.");
        if (color == null || !color.matches("#[0-9a-fA-F]{6}"))
            throw new IllegalArgumentException("Selecciona un color válido.");
        Categoria existente = repository.findByNombre(nombre).orElse(null);
        boolean reactivada = false;
        Categoria categoria;
        // Si no hay ID, se registra o se recupera una fila inactiva con los mismos datos.
        if (id == null) {
            if (existente != null && existente.isEstatus())
                throw new IllegalArgumentException("Ya existe una categoría activa con ese nombre.");

            categoria = existente == null ? new Categoria() : existente;
            reactivada = existente != null;
        } else {
            categoria = buscar(id);
            if (!categoria.isEstatus())
                throw new IllegalArgumentException("Reactiva la categoría antes de editarla.");
            if (existente != null && !existente.getId().equals(id))
                throw new IllegalArgumentException("Ese nombre pertenece a otra categoría, activa o inactiva.");
        }
        categoria.setNombre(nombre);
        categoria.setDescripcion(descripcion);
        categoria.setColorIdentificador(color.toUpperCase(java.util.Locale.ROOT));
        categoria.setEstatus(true);
        repository.saveAndFlush(categoria);
        return reactivada;
    }

    @Transactional
    // Cambia el estado activo sin borrar la fila y comprueba sus dependencias.
    public void cambiarEstatus(Long id, boolean activo) {
        Categoria categoria = buscar(id);
        if (!activo && eventos.existsByCategoriaIdAndEstatusTrue(id))
            throw new IllegalArgumentException("La categoría tiene eventos activos. Resuélvelos antes de desactivarla.");
        categoria.setEstatus(activo);
        repository.save(categoria);
    }
}
