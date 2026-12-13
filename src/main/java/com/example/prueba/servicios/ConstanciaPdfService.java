package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class ConstanciaPdfService {
    private static final Color GUINDA=new Color(100,37,54), ORO=new Color(158,119,60), TINTA=new Color(60,70,86);
    public byte[] generar(Inscripcion alumno,Constancia constancia,AsistenciaSesionService.Dias dias,List<Agenda> agenda) {
        try {
            var salida=new ByteArrayOutputStream(); var pdf=new Document(PageSize.A4); var escritor=PdfWriter.getInstance(pdf,salida);
            pdf.addTitle("Constancia de participación - "+alumno.getEvento().getTitulo()); pdf.addAuthor("EventoITCH"); pdf.open();
            var fondo=escritor.getDirectContentUnder(); float ancho=PageSize.A4.getWidth(), alto=PageSize.A4.getHeight();
            fondo.setColorFill(new Color(253,252,249)); fondo.rectangle(0,0,ancho,alto); fondo.fill();
            fondo.setColorFill(GUINDA); fondo.rectangle(0,alto-13,ancho,13); fondo.rectangle(0,0,ancho,13); fondo.fill();
            fondo.setColorStroke(ORO); fondo.setLineWidth(1); fondo.rectangle(30,30,ancho-60,alto-60); fondo.stroke();
            fondo.setColorStroke(GUINDA); fondo.setLineWidth(.5f); fondo.rectangle(35,35,ancho-70,alto-70); fondo.stroke();
            var recurso=new ClassPathResource("static/images/logo-tec.png");
            try(var entrada=recurso.getInputStream()) {
                var logo=Image.getInstance(entrada.readAllBytes()); logo.scaleToFit(53,80); logo.setAbsolutePosition(ancho-120,alto-119); pdf.add(logo);
                var marca=Image.getInstance(logo); marca.scaleToFit(220,325); marca.setAbsolutePosition((ancho-marca.getScaledWidth())/2,300);
                fondo.saveState(); var transparencia=new PdfGState(); transparencia.setFillOpacity(.045f); fondo.setGState(transparencia); fondo.addImage(marca); fondo.restoreState();
            }
            var lienzo=escritor.getDirectContent();
            bloque(lienzo,"Educación",58,alto-86,325,alto-52,21,18,GUINDA,Font.BOLD,Element.ALIGN_LEFT);
            bloque(lienzo,"Secretaría de Educación Pública",59,alto-102,340,alto-83,8,8,TINTA,Font.NORMAL,Element.ALIGN_LEFT);
            bloque(lienzo,"TECNOLÓGICO NACIONAL DE MÉXICO",60,665,ancho-60,696,14,12,TINTA,Font.BOLD,Element.ALIGN_CENTER);
            bloque(lienzo,"Instituto Tecnológico de Chilpancingo",60,640,ancho-60,667,12,11,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,"otorga la presente",60,610,ancho-60,637,11,10,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,"CONSTANCIA",55,559,ancho-55,609,32,28,ORO,Font.BOLD,Element.ALIGN_CENTER);
            bloque(lienzo,"DE PARTICIPACIÓN",60,534,ancho-60,561,12,11,GUINDA,Font.BOLD,Element.ALIGN_CENTER);
            bloque(lienzo,"A",60,501,ancho-60,527,11,10,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,alumno.getEstudiante().toUpperCase(Locale.forLanguageTag("es-MX")),65,415,ancho-65,499,25,14,TINTA,Font.BOLD,Element.ALIGN_CENTER);
            var fecha=DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy",Locale.forLanguageTag("es-MX"));
            var fechas=agenda.stream().map(Agenda::getFecha).sorted().distinct().toList();
            String periodo=fechas.isEmpty() ? "" : fechas.size()==1 ? ", realizado el "+fechas.get(0).format(fecha) : ", realizado del "+fechas.get(0).format(fecha)+" al "+fechas.get(fechas.size()-1).format(fecha);
            String texto="Por su participación en el evento «"+alumno.getEvento().getTitulo()+"»"+periodo+".\n\nAcreditó asistencia en "+dias.asistidos()+" de "+dias.programados()+(dias.programados()==1 ? " día programado" : " días programados")+", cubriendo el porcentaje mínimo requerido para la emisión de esta constancia.";
            bloque(lienzo,texto,68,263,ancho-68,413,13,10,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            lienzo.setColorStroke(ORO); lienzo.setLineWidth(1); lienzo.moveTo(155,202); lienzo.lineTo(ancho-155,202); lienzo.stroke();
            bloque(lienzo,alumno.getEvento().getOrganizador(),70,164,ancho-70,197,12,9,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,"Responsable del evento",60,139,ancho-60,166,10,9,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,"Chilpancingo de los Bravo, Gro., a "+constancia.getFechaEmision().toLocalDate().format(fecha)+".",58,95,ancho-58,127,10,9,ORO,Font.NORMAL,Element.ALIGN_CENTER);
            bloque(lienzo,"Folio: "+constancia.getFolioUnico(),48,59,ancho-48,80,8,7,TINTA,Font.NORMAL,Element.ALIGN_CENTER);
            pdf.close(); return salida.toByteArray();
        } catch(java.io.IOException ex) { throw new IllegalStateException("No se pudo cargar el escudo de la constancia.",ex); }
    }
    // Ajusta el tamaño del texto para mantener nombres y títulos largos dentro de su área.
    private void bloque(PdfContentByte lienzo,String texto,float x,float y,float derecha,float arriba,int max,int min,Color color,int estilo,int alineacion) {
        for(int tam=max;tam>=min;tam--) {
            var frase=new Phrase(texto,new Font(Font.HELVETICA,tam,estilo,color));
            var prueba=new ColumnText(lienzo); prueba.setSimpleColumn(frase,x,y,derecha,arriba,tam*1.45f,alineacion);
            if (!ColumnText.hasMoreText(prueba.go(true))) { var columna=new ColumnText(lienzo); columna.setSimpleColumn(frase,x,y,derecha,arriba,tam*1.45f,alineacion); columna.go(); return; }
        }
        throw new IllegalArgumentException("El texto de la constancia es demasiado largo.");
    }
}
