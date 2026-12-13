package com.example.prueba.configuracion;

import com.example.prueba.repositorios.AutenticacionRepository;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import java.time.LocalDateTime;

@Configuration
public class SeguridadConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService usuariosAutenticados(AutenticacionRepository cuentas) {
        return nombre -> {
            var cuenta = cuentas.findByUsername(nombre)
                    .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
            var usuario = cuenta.getUsuario();
            return User.withUsername(nombre).password(cuenta.getPasswordHash())
                    .roles(usuario.getTipoUsuario().getNombre())
                    .disabled(!usuario.isEstatus() || !usuario.getTipoUsuario().isEstatus()).build();
        };
    }

    private boolean usuarioOrganizador(org.springframework.security.core.Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ORGANIZADOR"));
    }

    // El estudiante no puede entrar a las rutas administrativas aunque escriba la URL.
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, AutenticacionRepository cuentas) throws Exception {
        http.authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/css/**", "/images/**", "/", "/inicio", "/clima", "/login", "/registro", "/configuracion-inicial", "/error").permitAll()
                .requestMatchers("/usuario", "/usuario/**", "/tipo-usuario", "/tipo-usuario/**").hasRole("ADMINISTRADOR")
                .requestMatchers("/asistencia/constancia/**").hasAnyRole("ADMINISTRADOR", "ORGANIZADOR")
                .requestMatchers("/acceso-qr/**").hasAnyRole("ADMINISTRADOR", "ORGANIZADOR", "DOCENTE", "ESTUDIANTE")
                .requestMatchers("/asistencia", "/asistencia/**").hasAnyRole("ADMINISTRADOR", "ORGANIZADOR", "DOCENTE")
                .requestMatchers("/alumno/**").hasAnyRole("ESTUDIANTE", "INVITADO", "DOCENTE")
                .requestMatchers("/docente/**").hasRole("DOCENTE").requestMatchers("/participacion/*/inscribir", "/participacion/*/asistencia/corregir/**", "/participacion/*/constancia/**", "/participacion/*/asistencia/qr", "/participacion/*/recordatorio", "/participacion/*/leida/**").hasRole("ADMINISTRADOR").requestMatchers("/evento/**", "/agenda/**", "/participacion/**").hasAnyRole("ADMINISTRADOR", "ORGANIZADOR").requestMatchers("/organizador/**").hasAnyRole("ORGANIZADOR", "ADMINISTRADOR").anyRequest().hasRole("ADMINISTRADOR"))
            .formLogin(login -> login.loginPage("/login").successHandler((request, response, auth) -> {
                var cuenta = cuentas.findByUsername(auth.getName()).orElseThrow();
                cuenta.setUltimoAcceso(LocalDateTime.now());
                cuentas.save(cuenta);
                boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR"));
                var destino = new org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler();
                destino.setDefaultTargetUrl(admin ? "/evento/listarevento" : usuarioOrganizador(auth) ? "/organizador/solicitudes" : "/alumno/eventos");
                destino.onAuthenticationSuccess(request, response, auth);
            }))
            .logout(logout -> logout.logoutSuccessUrl("/login?salir"));
        http.addFilterBefore(new CuentaActivaFilter(cuentas),
                org.springframework.security.web.access.intercept.AuthorizationFilter.class);
        // La protección CSRF permanece activa; Thymeleaf agrega el token en los formularios POST.
        return http.build();
    }
}
