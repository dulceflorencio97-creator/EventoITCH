package com.example.prueba;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

// Las pruebas anteriores verifican el CRUD. Las nuevas prueban la seguridad real por separado.
@TestConfiguration
public class SinSeguridadPruebas {
    @Bean @Order(0)
    SecurityFilterChain pruebasCrud(HttpSecurity http) throws Exception {
        return http.securityMatcher("/**").csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
}
