package com.example.prueba;
import com.example.prueba.modelos.*;
import com.example.prueba.servicios.*;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class ConstanciaPdfTests {
    private byte[] documento(String nombre,String titulo) {
        Evento e=new Evento(); e.setTitulo(titulo); e.setOrganizador("Nombre del responsable"); e.setPorcentajeAsistencia(80);
        Inscripcion i=new Inscripcion(); i.setEstudiante(nombre); i.setMatricula("EJEMPLO-001"); i.setEvento(e);
        Constancia c=new Constancia(); c.setInscripcion(i); c.setFechaEmision(LocalDateTime.of(2026,12,7,12,0)); c.setFolioUnico("00000000-0000-0000-0000-000000000001");
        var agenda=new ArrayList<Agenda>(); for(int dia=3;dia<=7;dia++) { Agenda a=new Agenda(); a.setFecha(LocalDate.of(2026,12,dia)); agenda.add(a); }
        return new ConstanciaPdfService().generar(i,c,new AsistenciaSesionService.Dias(5,4,4),agenda);
    }
    @Test void constanciaVerticalEnUnaPagina() throws Exception {
        byte[] bytes=documento("Nombre del participante","Jornadas académicas de ingeniería y tecnología");
        try(var lector=new PdfReader(bytes)) {
            assertEquals(1,lector.getNumberOfPages()); assertTrue(lector.getPageSize(1).getHeight()>lector.getPageSize(1).getWidth());
            String texto=new PdfTextExtractor(lector).getTextFromPage(1); assertTrue(texto.contains("CONSTANCIA")); assertTrue(texto.contains("NOMBRE DEL PARTICIPANTE")); assertTrue(texto.contains("4 de 5 días"));
        }
        Files.write(Path.of("target/constancia-vista-previa.pdf"),bytes);
    }
    @Test void nombresYTitulosLargosNoGeneranOtraPagina() throws Exception {
        byte[] bytes=documento("Nombre compuesto del participante ".repeat(4).strip(),"Jornada de investigación y desarrollo tecnológico ".repeat(4).strip());
        try(var lector=new PdfReader(bytes)) { assertEquals(1,lector.getNumberOfPages()); }
        Files.write(Path.of("target/constancia-textos-largos.pdf"),bytes);
    }
}
