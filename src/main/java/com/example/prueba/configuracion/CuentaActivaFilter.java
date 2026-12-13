package com.example.prueba.configuracion;

import com.example.prueba.repositorios.AutenticacionRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

// Si se desactiva la cuenta o se cambia su rol, debe volver a iniciar sesión.
public class CuentaActivaFilter extends OncePerRequestFilter {
    private final AutenticacionRepository cuentas;
    public CuentaActivaFilter(AutenticacionRepository cuentas) { this.cuentas = cuentas; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            var cuenta = cuentas.findByUsername(auth.getName()).orElse(null);
            if (cuenta == null || !cuenta.getUsuario().isEstatus() || !cuenta.getUsuario().getTipoUsuario().isEstatus()
                    || auth.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_" + cuenta.getUsuario().getTipoUsuario().getNombre()))) {
                SecurityContextHolder.clearContext();
                if (request.getSession(false) != null) request.getSession(false).invalidate();
                response.sendRedirect(request.getContextPath() + "/login?error");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
