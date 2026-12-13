package com.example.prueba.controladores;

import com.example.prueba.modelos.Evento;
import com.example.prueba.servicios.EventoService;
import org.springframework.stereotype.Controller;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/evento")
// Atiende el registro, la búsqueda, la edición y la consulta de eventos.
public class EventoController {
    private final EventoService service;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public EventoController(EventoService service) { this.service = service; }
    @InitBinder("evento")
    // Limita los campos que el formulario puede enviar al servidor.
    public void campos(WebDataBinder binder) {
        binder.setAllowedFields("id", "titulo", "descripcion", "categoria.id", "espacio.id", "organizador", "organizadorUsuario.id", "porcentajeAsistencia", "cupoMaximo", "esAlAireLibre", "estado");
    }
    @GetMapping({"", "/listarevento"})
    // Consulta los registros que coinciden con los filtros recibidos.
    public String listar(@RequestParam(defaultValue = "false") boolean inactivas,
            @RequestParam(required = false) Long id, @RequestParam(defaultValue = "") String nombre,
            @RequestParam(defaultValue = "") String lugar, Model model) {
        model.addAttribute("eventos", service.listar(!inactivas, id, nombre, lugar));
        model.addAttribute("inactivas", inactivas); model.addAttribute("id", id);
        model.addAttribute("nombre", nombre); model.addAttribute("lugar", lugar);
        return "eventos/lista";
    }
    // Carga las categorías y los espacios disponibles en los selectores.
    private void opciones(Model model) { model.addAttribute("categorias", service.categorias()); model.addAttribute("espacios", service.espacios()); model.addAttribute("organizadores", service.organizadores()); }
    @GetMapping("/creareventos")
    // Prepara un formulario vacío para registrar nuevos datos.
    public String crear(Model model) { model.addAttribute("evento", new Evento()); opciones(model); return "eventos/formulario"; }
    @GetMapping("/editar/{id}")
    // Carga los datos existentes en el formulario de edición.
    public String editar(@PathVariable Long id, Model model) { model.addAttribute("evento", service.buscar(id)); opciones(model); return "eventos/formulario"; }
    @GetMapping("/detalle/{id}")
    // Carga el registro para mostrar toda su información sin modificarlo.
    public String detalle(@PathVariable Long id, Model model) { model.addAttribute("evento", service.buscar(id)); model.addAttribute("periodo", service.periodo(id)); return "eventos/detalle"; }
    @PostMapping("/guardar")
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public String guardar(@ModelAttribute("evento") Evento evento, BindingResult binding, Model model, RedirectAttributes redirect,
            @RequestParam(defaultValue="") String continuar) {
        opciones(model);
        if (binding.hasErrors()) { model.addAttribute("error", "Revisa el cupo y las opciones seleccionadas."); return "eventos/formulario"; }
        try {
            boolean reactivado = service.guardar(evento);
            redirect.addFlashAttribute("mensaje", reactivado ? "Evento reactivado y actualizado." : "Evento guardado.");
            if ("participantes".equals(continuar)) return "redirect:/participacion/" + evento.getId();
            return "redirect:/evento/listarevento";
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            model.addAttribute("error", ex instanceof IllegalArgumentException ? ex.getMessage() : "Ya existe un evento con ese nombre. Usa un nombre diferente.");
            return "eventos/formulario";
        }
    }
    @PostMapping({"/desactivar/{id}", "/eliminar/{id}"})
    // Solicita la baja lógica del registro, conservando sus datos.
    public String desactivar(@PathVariable Long id, RedirectAttributes redirect) { return estado(id, false, redirect); }
    @PostMapping("/reactivar/{id}")
    // Solicita la activación de un registro que se encuentra inactivo.
    public String reactivar(@PathVariable Long id, RedirectAttributes redirect) { return estado(id, true, redirect); }
    // Realiza el cambio de estatus y devuelve al usuario al listado.
    private String estado(Long id, boolean activo, RedirectAttributes redirect) {
        try { service.cambiarEstatus(id, activo); redirect.addFlashAttribute("mensaje", activo ? "Evento reactivado." : "Evento eliminado."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/evento/listarevento";
    }
}
