package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.AutenticacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;

@Service
public class PermisosEventoService {
    private final AutenticacionRepository cuentas;
    public PermisosEventoService(AutenticacionRepository cuentas) { this.cuentas=cuentas; }
    public boolean esOrganizador() {
        var sesion=SecurityContextHolder.getContext().getAuthentication();
        return sesion!=null && sesion.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ORGANIZADOR"));
    }
    public Usuario actual() {
        return cuentas.findByUsername(SecurityContextHolder.getContext().getAuthentication().getName()).orElseThrow().getUsuario();
    }
    // Cada organizador administra únicamente los eventos que tiene asignados.
    public boolean puedeVer(Evento evento) {
        return !esOrganizador() || evento.getOrganizadorUsuario()!=null && evento.getOrganizadorUsuario().getId().equals(actual().getId());
    }
    public void comprobar(Evento evento) {
        if (!puedeVer(evento)) throw new AccessDeniedException("El evento pertenece a otro organizador.");
    }
}
