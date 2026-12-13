package com.example.prueba.controladores;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.ui.Model;

@ControllerAdvice
public class MenuControllerAdvice {
    @ModelAttribute
    public void menu(HttpServletRequest request, Model model) {
        model.addAttribute("menuRuta", request.getServletPath());
        model.addAttribute("sesionIniciada", request.getUserPrincipal() != null);
        model.addAttribute("esOrganizador", request.isUserInRole("ORGANIZADOR")); model.addAttribute("esDocente", request.isUserInRole("DOCENTE")); model.addAttribute("esInvitado", request.isUserInRole("INVITADO")); model.addAttribute("esAdministrador", request.isUserInRole("ADMINISTRADOR"));
    }
}
