package com.example.prueba.controladores;

import com.example.prueba.modelos.Categoria;
import com.example.prueba.servicios.CategoriaService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
// Recibe las solicitudes web de categorías y selecciona la vista correspondiente.
public class CategoriaController {
    private final CategoriaService service;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public CategoriaController(CategoriaService service) { this.service = service; }


    @GetMapping({"/categorias", "/categoria", "/categoria/listarcategoria", "/categoría", "/categoría/listarcategoria"})
    // Consulta los registros que coinciden con los filtros recibidos.
    public String listar(@RequestParam(defaultValue = "false") boolean inactivas,
            @RequestParam(required = false) Long id, @RequestParam(defaultValue = "") String nombre, Model model) {
        model.addAttribute("categorias", service.listar(!inactivas, id, nombre));
        model.addAttribute("inactivas", inactivas);
        model.addAttribute("id", id); model.addAttribute("nombre", nombre);
        return "categorias/lista";
    }

    @GetMapping({"/categorias/nueva", "/categoria/crearcategoria", "/categoría/crearcategoria"})
    // Prepara un formulario vacío para registrar una categoría.
    public String nueva(Model model) {
        model.addAttribute("categoria", new Categoria());
        return "categorias/formulario";
    }

    @GetMapping({"/categorias/{id}/editar", "/categoria/editar/{id}", "/categoría/editar/{id}"})
    // Carga los datos existentes en el formulario de edición.
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("categoria", service.buscar(id));
        return "categorias/formulario";
    }

    @GetMapping({"/categoria/detalle/{id}", "/categoría/detalle/{id}"})
    // Carga el registro para mostrar toda su información sin modificarlo.
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("categoria", service.buscar(id));
        return "categorias/detalle";
    }

    @PostMapping({"/categorias/guardar", "/categoria/guardar", "/categoría/guardar"})
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public String guardar(@RequestParam(required = false) Long id,
            @RequestParam(defaultValue = "") String nombre,
            @RequestParam(defaultValue = "") String descripcion,
            @RequestParam(defaultValue = "") String colorIdentificador,
            Model model, RedirectAttributes redirect) {
        try {
            boolean reactivada = service.guardar(id, nombre, descripcion, colorIdentificador);
            redirect.addFlashAttribute("mensaje", reactivada ? "Categoría reactivada y actualizada." : "Categoría guardada.");
            return "redirect:/categoria/listarcategoria";
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            Categoria categoria = new Categoria();
            categoria.setId(id); categoria.setNombre(nombre); categoria.setDescripcion(descripcion);
            categoria.setColorIdentificador(colorIdentificador);
            model.addAttribute("categoria", categoria);
            model.addAttribute("error", ex instanceof IllegalArgumentException ? ex.getMessage()
                    : "Ya existe una categoría con ese nombre. Revisa también las inactivas.");
            return "categorias/formulario";
        }
    }

    @PostMapping({"/categorias/{id}/desactivar", "/categoria/desactivar/{id}", "/categoria/eliminar/{id}", "/categoría/desactivar/{id}"})
    // Solicita la baja lógica del registro, conservando sus datos.
    public String desactivar(@PathVariable Long id, RedirectAttributes redirect) {
        try { service.cambiarEstatus(id, false); }
        catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
            return "redirect:/categoria/listarcategoria";
        }
        redirect.addFlashAttribute("mensaje", "Categoría eliminada.");
        return "redirect:/categoria/listarcategoria";
    }

    @PostMapping({"/categorias/{id}/reactivar", "/categoria/reactivar/{id}", "/categoría/reactivar/{id}"})
    // Solicita la activación de un registro que se encuentra inactivo.
    public String reactivar(@PathVariable Long id, RedirectAttributes redirect) {
        service.cambiarEstatus(id, true);
        redirect.addFlashAttribute("mensaje", "Categoría reactivada.");
        return "redirect:/categoria/listarcategoria";
    }
}
