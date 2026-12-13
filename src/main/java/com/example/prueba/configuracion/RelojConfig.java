package com.example.prueba.configuracion;
import java.time.*;
import org.springframework.context.annotation.*;
@Configuration
public class RelojConfig {
    @Bean public Clock reloj() { return Clock.system(ZoneId.of("America/Mexico_City")); }
}
