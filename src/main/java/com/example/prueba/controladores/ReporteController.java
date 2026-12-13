package com.example.prueba.controladores;

import com.example.prueba.servicios.ReporteService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/organizador/reportes")
public class ReporteController {
    private final ReporteService reportes;
    public ReporteController(ReporteService reportes) { this.reportes=reportes; }
    @GetMapping
    public String consultar(@RequestParam(required=false) Long eventoId,Model model) {
        model.addAttribute("eventos",reportes.eventos()); model.addAttribute("eventoId",eventoId);
        if (eventoId!=null) model.addAttribute("reporte",reportes.consultar(eventoId));
        return "organizador/reportes";
    }
    @GetMapping("/{id}/csv")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=reporte-evento-"+id+".csv")
            .body(reportes.csv(id).getBytes(StandardCharsets.UTF_8));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> error(IllegalArgumentException ex) { return ResponseEntity.badRequest().body(ex.getMessage()); }
}
