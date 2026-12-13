package com.example.prueba.controladores;

import com.example.prueba.servicios.AccesoEventoService;
import com.example.prueba.servicios.PermisosEventoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/acceso-qr")
public class AccesoQrController {
    private final AccesoEventoService acceso;
    private final PermisosEventoService permisos;
    private final com.example.prueba.servicios.AlumnoService alumnos;
    public AccesoQrController(AccesoEventoService acceso, PermisosEventoService permisos, com.example.prueba.servicios.AlumnoService alumnos) {
        this.acceso = acceso; this.permisos = permisos; this.alumnos=alumnos;
    }

    @GetMapping("/{token}")
    public String abrir(@PathVariable String token, Model model, jakarta.servlet.http.HttpServletRequest request) {
        try {
            var evento = comprobar(token,request);
            permisos.comprobar(evento);
            model.addAttribute("token", token);
            model.addAttribute("evento", evento.getTitulo());
        } catch (IllegalArgumentException ex) { model.addAttribute("error", ex.getMessage()); }
        return "participacion/escanear";
    }

    @PostMapping("/{token}")
    public String registrar(@PathVariable String token, Model model, jakarta.servlet.http.HttpServletRequest request) {
        try {
            var evento = comprobar(token,request);
            permisos.comprobar(evento);
            if (request.isUserInRole("ESTUDIANTE")) alumnos.asistirQr(acceso.inscripcionQr(token).getId(),null,token,request.getUserPrincipal().getName());
            else acceso.asistirQr(evento.getId(), token);
            model.addAttribute("evento", evento.getTitulo());
            model.addAttribute("mensaje", "Asistencia registrada correctamente.");
        } catch (IllegalArgumentException ex) { model.addAttribute("error", ex.getMessage()); }
        return "participacion/escanear";
    }
    private com.example.prueba.modelos.Evento comprobar(String token,jakarta.servlet.http.HttpServletRequest request) {
        var inscripcion=acceso.inscripcionQr(token);
        if (request.isUserInRole("ESTUDIANTE")) alumnos.propia(inscripcion.getId(),request.getUserPrincipal().getName());
        if (request.isUserInRole("DOCENTE") && inscripcion.getUsuario()!=null && !"ESTUDIANTE".equals(inscripcion.getUsuario().getTipoUsuario().getNombre()))
            throw new org.springframework.security.access.AccessDeniedException("El maestro solo registra asistencia de alumnos.");
        permisos.comprobar(inscripcion.getEvento()); return inscripcion.getEvento();
    }}
