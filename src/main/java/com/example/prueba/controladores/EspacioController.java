package com.example.prueba.controladores;

import com.example.prueba.modelos.Espacio;
import com.example.prueba.servicios.EspacioService;
import org.springframework.stereotype.Controller;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/espacio")
// Atiende los formularios, detalles y fotografías de los espacios.
public class EspacioController {
    private final EspacioService service;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public EspacioController(EspacioService service) { this.service = service; }
    @InitBinder("espacio")
    // Limita los campos que el formulario puede enviar al servidor.
    public void campos(WebDataBinder binder) {
        binder.setAllowedFields("id", "nombre", "tipo", "capacidad", "esAlAireLibre", "ubicacionFisica", "estadoOperativo");
    }
    @GetMapping({"", "/listarespacio"})
    // Consulta los registros que coinciden con los filtros recibidos.
    public String listar(@RequestParam(defaultValue = "false") boolean inactivas,
                         @RequestParam(defaultValue = "") String nombre, Model model) {
        model.addAttribute("espacios", service.listar(!inactivas, nombre));
        model.addAttribute("nombre", nombre); model.addAttribute("inactivas", inactivas);
        return "espacios/lista";
    }
    @GetMapping("/crearespacio")
    // Prepara un formulario vacío para registrar nuevos datos.
    public String crear(Model model) { model.addAttribute("espacio", new Espacio()); return "espacios/formulario"; }
    @GetMapping("/editar/{id}")
    // Carga los datos existentes en el formulario de edición.
    public String editar(@PathVariable Long id, Model model) { model.addAttribute("espacio", service.buscar(id)); return "espacios/formulario"; }
    @GetMapping("/detalle/{id}")
    // Carga el registro para mostrar toda su información sin modificarlo.
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("espacio", service.buscar(id));
        return "espacios/detalle";
    }

    @PostMapping("/guardar")
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public String guardar(@ModelAttribute("espacio") Espacio espacio, BindingResult binding, @RequestParam(required = false) MultipartFile foto, Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) { model.addAttribute("error", "Revisa los datos. La capacidad debe ser un número entero."); return "espacios/formulario"; }
        try {
            boolean reactivado = service.guardar(espacio, foto);
            redirect.addFlashAttribute("mensaje", reactivado ? "Espacio reactivado y actualizado." : "Espacio guardado.");
            return "redirect:/espacio/listarespacio";
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            model.addAttribute("error", ex instanceof IllegalArgumentException ? ex.getMessage() : "Ya existe un espacio con ese nombre.");
            return "espacios/formulario";
        }
    }
    @GetMapping("/foto/{id}")
    // Devuelve la foto guardada como imagen PNG, o un error 404 si no hay foto.
    public ResponseEntity<byte[]> foto(@PathVariable Long id) {
        byte[] foto = service.buscar(id).getFotoLugar();
        if (foto == null || foto.length == 0) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(foto);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    // Muestra un mensaje cuando el archivo supera el tamaño permitido.
    public String fotoGrande(RedirectAttributes redirect) {
        redirect.addFlashAttribute("error", "La foto debe pesar máximo 1 MB.");
        return "redirect:/espacio/listarespacio";
    }

    @PostMapping({"/desactivar/{id}", "/eliminar/{id}"})
    // Solicita la baja lógica del registro, conservando sus datos.
    public String desactivar(@PathVariable Long id, RedirectAttributes redirect) { return estado(id, false, redirect); }
    @PostMapping("/reactivar/{id}")
    // Solicita la activación de un registro que se encuentra inactivo.
    public String reactivar(@PathVariable Long id, RedirectAttributes redirect) { return estado(id, true, redirect); }
    // Realiza el cambio de estatus y devuelve al usuario al listado.
    private String estado(Long id, boolean activo, RedirectAttributes redirect) {
        try { service.cambiarEstatus(id, activo); redirect.addFlashAttribute("mensaje", activo ? "Espacio reactivado." : "Espacio eliminado."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/espacio/listarespacio";
    }
}
