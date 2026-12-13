package com.example.prueba.servicios;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import java.net.http.HttpClient;
import java.time.*;
import java.util.*;

@Service
public class ClimaService {
    private final RestClient cliente;
    private List<Dia> dias=List.of();
    private LocalDateTime actualizado;
    private Instant proximaConsulta=Instant.MIN;
    private String error;

    public ClimaService() {
        var fabrica=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        cliente=RestClient.builder().requestFactory(fabrica).build();
    }
    public record Dia(LocalDate fecha, double minima, double maxima, int lluvia, double viento, int codigo) {
        // Estos umbrales son preventivos para actividades al aire libre.
        public String getAlerta() {
            if (codigo>=95) return "Pronóstico de tormenta";
            if (viento>=40) return "Viento de 40 km/h o más";
            if (lluvia>=60) return "Probabilidad de lluvia del 60% o más";
            return "";
        }
        public String getDescripcion() {
            if (codigo>=95) return "Tormenta";
            if (codigo>=71 && codigo<=77 || codigo==85 || codigo==86) return "Nieve";
            if (codigo>=51) return "Lluvia";
            if (codigo==45 || codigo==48) return "Niebla";
            if (codigo==0) return "Despejado";
            return "Nublado";
        }
    }
    public record Pronostico(List<Dia> dias, LocalDateTime actualizado, String error) {}

    // Se consulta Chilpancingo una vez cada 15 minutos y se conserva la última respuesta.
    @SuppressWarnings("unchecked")
    public synchronized Pronostico consultar() {
        if (Instant.now().isBefore(proximaConsulta)) return new Pronostico(dias,actualizado,error);
        try {
            Map<String,Object> respuesta=cliente.get().uri("https://api.open-meteo.com/v1/forecast?latitude=17.55&longitude=-99.5&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max,weather_code&timezone=America/Mexico_City&forecast_days=7").retrieve().body(Map.class);
            Map<String,List<?>> datos=(Map<String,List<?>>)respuesta.get("daily");
            List<Dia> nuevos=new ArrayList<>();
            for (int i=0;i<datos.get("time").size();i++) {
                nuevos.add(new Dia(LocalDate.parse(datos.get("time").get(i).toString()),numero(datos,"temperature_2m_min",i),
                    numero(datos,"temperature_2m_max",i),(int)numero(datos,"precipitation_probability_max",i),
                    numero(datos,"wind_speed_10m_max",i),(int)numero(datos,"weather_code",i)));
            }
            dias=List.copyOf(nuevos); actualizado=LocalDateTime.now(ZoneId.of("America/Mexico_City")); error=null;
            proximaConsulta=Instant.now().plusSeconds(900);
        } catch (RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(ClimaService.class).warn("No se pudo consultar Open-Meteo: {}",ex.toString());
            error="No se pudo actualizar el clima. Revisa tu conexión a internet.";
            proximaConsulta=Instant.now().plusSeconds(60);
        }
        return new Pronostico(dias,actualizado,error);
    }
    private double numero(Map<String,List<?>> datos,String campo,int i) {
        Object valor=datos.get(campo).get(i);
        if (!(valor instanceof Number)) throw new IllegalArgumentException("Pronóstico incompleto.");
        return ((Number)valor).doubleValue();
    }
}
