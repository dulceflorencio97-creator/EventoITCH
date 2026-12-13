package com.example.prueba.servicios;

import com.example.prueba.modelos.*;
import com.example.prueba.repositorios.*;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import javax.imageio.ImageIO;

@Service
@Transactional
public class AccesoEventoService {
    private final ParticipacionService participacion;
    private final CodigoQrRepository codigos;
    private final AsistenciaRepository asistencias;
    private final ConstanciaRepository constancias;
    private final HorarioService horario;
    private final AsistenciaSesionService sesiones;
    private final ConstanciaPdfService plantilla;
    @org.springframework.beans.factory.annotation.Value("${eventoitch.public-url:}")
    private String publicUrl;

    public AccesoEventoService(ParticipacionService participacion, CodigoQrRepository codigos,
            AsistenciaRepository asistencias, ConstanciaRepository constancias, HorarioService horario, AsistenciaSesionService sesiones, ConstanciaPdfService plantilla) {
        this.participacion = participacion;
        this.codigos = codigos;
        this.asistencias = asistencias;
        this.constancias = constancias; this.horario=horario; this.sesiones=sesiones; this.plantilla=plantilla;
    }

    public record Pase(String token, String imagen, LocalDateTime vence) {}

    // Un pase por inscripción: se conserva entre sesiones y consultas.
    public Pase generarQr(Long eventoId, Long id) {
        Evento evento = participacion.bloquearEvento(eventoId);
        Inscripcion inscripcion = validarEntrada(evento, id);
        
        LocalDateTime ahora = horario.ahora();
        CodigoQr qr = codigos.findByInscripcionId(id).orElseGet(CodigoQr::new);
        String token = qr.getToken();
        if (token == null || qr.isFueUsado() || qr.getFechaGeneracion().isBefore(inscripcion.getFechaInscripcion())) {
            token = UUID.randomUUID().toString();
            qr.setToken(token);
            qr.setFechaGeneracion(ahora);
        }
        qr.setInscripcion(inscripcion);
        qr.setCodigoHash(hash(token));
        qr.setFechaExpiracion(horario.sesiones(eventoId).stream()
                .map(s -> s.getFecha().atTime(s.getHoraFin())).max(LocalDateTime::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("Programa las fechas del evento antes de generar el QR.")));
        qr.setFueUsado(false);
        codigos.save(qr);
        return new Pase(token, imagenQr(urlQr(token)), qr.getFechaExpiracion());
    }

    public void asistirManual(Long eventoId, Long id) {
        asistirManual(eventoId,id,null);
    }

    public void asistirManual(Long eventoId,Long id,Long agendaId) {
        var inscripcion=validarEntrada(participacion.bloquearEvento(eventoId),id);
        sesiones.registrar(inscripcion,horario.paraAsistencia(eventoId,agendaId),"MANUAL");
    }
    public void asistirQr(Long eventoId,String token) { asistirQr(eventoId,token,null); }
    public void asistirQr(Long eventoId, String token,Long agendaId) {
        Evento evento = participacion.bloquearEvento(eventoId);
        if (token.contains("/acceso-qr/")) token = token.substring(token.lastIndexOf("/acceso-qr/") + 11);
        CodigoQr qr = codigos.findByCodigoHash(hash(token.strip()))
                .orElseThrow(() -> new IllegalArgumentException("Código QR inválido."));
        if (qr.isFueUsado() || !qr.getFechaExpiracion().isAfter(horario.ahora())
                || qr.getFechaGeneracion().isBefore(qr.getInscripcion().getFechaInscripcion()))
            throw new IllegalArgumentException("El código expiró, se reemplazó o ya fue utilizado.");
        sesiones.registrar(validarEntrada(evento,qr.getInscripcion().getId()),horario.paraAsistencia(eventoId,agendaId),"QR");
        // El mismo pase sirve para los siguientes días; registrar impide duplicar una sesión.
        
    }

    public Evento eventoQr(String token) {
        return inscripcionQr(token).getEvento();
    }

    public Inscripcion inscripcionQr(String token) {
        String valor=token.strip();
        if (valor.contains("/acceso-qr/")) valor=valor.substring(valor.lastIndexOf("/acceso-qr/")+11);
        return codigos.findByCodigoHash(hash(valor)).orElseThrow(() -> new IllegalArgumentException("Código QR inválido.")).getInscripcion();
    }
    private String urlQr(String token) {
        String base = publicUrl == null ? "" : publicUrl.strip();
        if (base.isEmpty()) {
            if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes() == null)
                base = "http://localhost:8080";
            else base = org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        }
        return base.replaceAll("/+$", "") + "/acceso-qr/" + token;
    }

    private Inscripcion validarEntrada(Evento evento, Long id) {
        participacion.comprobarEvento(evento);
        Inscripcion inscripcion = participacion.buscar(id);
        if (!inscripcion.getEvento().getId().equals(evento.getId())
                || !ParticipacionService.INSCRITO.equals(inscripcion.getEstado()))
            throw new IllegalArgumentException("Se necesita una inscripción confirmada para este evento.");

        return inscripcion;
    }

    // Si ya existe una constancia, se conserva su folio al volver a descargarla.
    
    public byte[] constancia(Long eventoId, Long id) {
        Evento evento = participacion.bloquearEvento(eventoId);
        Inscripcion inscripcion = participacion.buscar(id);
        if (!inscripcion.getEvento().getId().equals(eventoId)
                || "CANCELADO".equals(evento.getEstado())
                || !"INSCRITO".equals(inscripcion.getEstado()) || sesiones.porcentaje(inscripcion)<evento.getPorcentajeAsistencia())
            throw new IllegalArgumentException("No se cumple el porcentaje mínimo de asistencia requerido para la constancia.");
        Constancia constancia = constancias.findByInscripcionId(id).orElseGet(() -> {
            Constancia nueva = new Constancia();
            
            nueva.setInscripcion(inscripcion);
            nueva.setFolioUnico(UUID.randomUUID().toString());
            nueva.setFechaEmision(LocalDateTime.now());
            
            nueva.setPlantillaUsada("Constancia de participación");
            nueva.setUrlDocumentoPdf("/participacion/" + eventoId + "/constancia/" + id);
            return constancias.save(nueva);
        });
        return plantilla.generar(inscripcion,constancia,sesiones.resumenDias(inscripcion),horario.sesiones(eventoId));
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private String imagenQr(String token) {
        try {
            var matriz = new QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 240, 240);
            BufferedImage imagen = new BufferedImage(240, 240, BufferedImage.TYPE_BYTE_BINARY);
            for (int y = 0; y < 240; y++)
                for (int x = 0; x < 240; x++)
                    imagen.setRGB(x, y, matriz.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            ImageIO.write(imagen, "png", salida);
            return Base64.getEncoder().encodeToString(salida.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo generar el QR.", ex);
        }
    }
}
