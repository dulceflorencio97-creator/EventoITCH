package com.example.prueba.controladores;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import com.example.prueba.modelos.Agenda;
import com.example.prueba.servicios.AgendaService;
import org.springframework.stereotype.Controller;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/agenda")
// Atiende los formularios, filtros y detalles de las reservas.
public class AgendaController {
    private final AgendaService service;
    // Recibe los componentes que Spring necesita para trabajar con este módulo.
    public AgendaController(AgendaService service) { this.service = service; }
    @InitBinder("agenda")
    // Limita los campos que el formulario puede enviar al servidor.
    public void campos(WebDataBinder binder) { binder.setAllowedFields("id", "evento.id", "espacio.id", "fecha", "fechaHasta", "horaInicio", "horaFin"); }
    @GetMapping({"", "/listaragenda"})
    // Consulta los registros que coinciden con los filtros recibidos.
    public String listar(@RequestParam(defaultValue = "false") boolean inactivas,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime hora,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime inicio,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime fin,
        @RequestParam(defaultValue = "") String evento, @RequestParam(defaultValue = "") String espacio, Model model) {
        model.addAttribute("inactivas", inactivas); model.addAttribute("fecha", fecha);
        model.addAttribute("desde", desde); model.addAttribute("hasta", hasta); model.addAttribute("hora", hora);
        model.addAttribute("inicio", inicio); model.addAttribute("fin", fin);
        model.addAttribute("evento", evento); model.addAttribute("espacio", espacio);
        try { model.addAttribute("reservas", service.listar(!inactivas, fecha, desde, hasta, hora, inicio, fin, evento, espacio)); }
        catch (IllegalArgumentException ex) { model.addAttribute("error", ex.getMessage()); model.addAttribute("reservas", List.of()); }
        return "agenda/lista";
    }
    @GetMapping("/crearagenda")
    // Prepara un formulario vacío para registrar nuevos datos.
    public String crear(@RequestParam(required=false) Long eventoId, Model model) {
        var eventos = service.eventos();
        Agenda nueva = new Agenda();
        if (eventoId != null) eventos.stream().filter(e -> e.getId().equals(eventoId)).findFirst().ifPresent(e -> {
            nueva.setEvento(e); nueva.setEspacio(e.getEspacio());
        });
        model.addAttribute("agenda", nueva); model.addAttribute("eventos", eventos); model.addAttribute("espacios",service.espacios()); return "agenda/formulario";
    }
    @GetMapping("/editar/{id}")
    // Carga los datos existentes en el formulario de edición.
    public String editar(@PathVariable Long id, Model model) { model.addAttribute("agenda", service.buscar(id)); model.addAttribute("eventos", service.eventos()); model.addAttribute("espacios",service.espacios()); return "agenda/formulario"; }
    @GetMapping("/detalle/{id}")
    // Carga el registro para mostrar toda su información sin modificarlo.
    public String detalle(@PathVariable Long id, Model model) { model.addAttribute("agenda", service.buscar(id)); return "agenda/detalle"; }
    @PostMapping("/guardar")
    // Valida los datos y guarda un registro nuevo o los cambios de uno existente.
    public String guardar(@ModelAttribute("agenda") Agenda agenda, BindingResult binding, Model model, RedirectAttributes redirect) {
        model.addAttribute("eventos", service.eventos()); model.addAttribute("espacios",service.espacios());
        if (binding.hasErrors()) { model.addAttribute("error", "Revisa la fecha, las horas y el evento."); return "agenda/formulario"; }
        try {
            boolean reactivada = service.guardarRango(agenda);
            redirect.addFlashAttribute("mensaje", reactivada ? "Reserva reactivada." : "Reserva guardada.");
            return "redirect:/agenda/listaragenda";
        } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
            model.addAttribute("error", ex instanceof IllegalArgumentException ? ex.getMessage() : "Ya existe una reserva con esos datos.");
            return "agenda/formulario";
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
        try { service.cambiarEstatus(id, activo); redirect.addFlashAttribute("mensaje", activo ? "Reserva reactivada." : "Reserva eliminada."); }
        catch (IllegalArgumentException ex) { redirect.addFlashAttribute("error", ex.getMessage()); }
        return "redirect:/agenda/listaragenda";
    }
}
