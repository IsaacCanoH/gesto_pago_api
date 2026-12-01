package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.model.gestopago.GestoPagoComprobanteCorreo;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class GestoPagoComprobanteRenderer {
    private static final DateTimeFormatter FECHA = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-MX"))
            .withZone(ZoneId.of("America/Mexico_City"));

    public GestoPagoComprobanteCorreo crear(GestoPagoPago pago, GestoPagoUsuario usuario) {
        boolean exitoso = pago.getEstatus() == GestoPagoEstadoPago.EXITOSO;
        if (!exitoso && pago.getEstatus() != GestoPagoEstadoPago.FALLIDO) {
            throw new IllegalArgumentException("El pago todavía no tiene un resultado definitivo");
        }
        var cliente = usuario.getCliente();
        String nombre = java.util.stream.Stream.of(cliente.getNombre(), cliente.getSegundoNombre(),
                cliente.getApellidoPaterno(), cliente.getApellidoMaterno())
                .filter(valor -> valor != null && !valor.isBlank()).collect(Collectors.joining(" "));
        String estado = exitoso ? "Exitoso" : "Fallido";
        String asunto = "Comprobante de pago " + estado.toLowerCase(Locale.ROOT) + " - " + pago.getUpc();
        var datos = new LinkedHashMap<String, String>();
        datos.put("Estado", estado);
        datos.put("Servicio", pago.getProducto().getServicio());
        datos.put("Producto", pago.getProducto().getProducto());
        datos.put("Importe", "$" + pago.getMontoPago().setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " MXN");
        datos.put("UPC", pago.getUpc());
        datos.put("Fecha de resolución", FECHA.format(pago.getFechaResolucion()) + " (Ciudad de México)");
        String cuenta = pago.getCuenta().getNumeroCuenta();
        datos.put("Cuenta de cargo", "**** " + cuenta.substring(Math.max(0, cuenta.length() - 4)));
        if (exitoso) {
            agregar(datos, "Autorización", pago.getNumeroAutorizacion());
        } else {
            agregar(datos, "Motivo de fallo", pago.getDetalleComunicacion());
            agregar(datos, "Mensaje de GestoPago", pago.getMensajeProveedor());
        }
        String leyenda = pago.getLeyendaProducto() == null ? ""
                : pago.getLeyendaProducto().replaceAll("(?i)<br\\s*/?>", "\n").trim();
        String leyendaHtml = leyenda.isEmpty() ? "" : """
                <tr><td style="padding:0 28px 26px"><p style="margin:0;color:#665B74;font-size:13px;line-height:1.6;overflow-wrap:anywhere;word-break:break-word">%s</p></td></tr>
                """.formatted(escapar(leyenda).replace("\n", "<br>"));
        String filas = datos.entrySet().stream().map(entry -> """
                <tr><td style="padding:12px;border-bottom:1px solid #E5E1EB;color:#665B74;width:42%%;vertical-align:top">%s</td>
                <td style="padding:12px;border-bottom:1px solid #E5E1EB;text-align:right;overflow-wrap:anywhere;word-wrap:break-word;word-break:break-word;vertical-align:top">%s</td></tr>
                """.formatted(escapar(entry.getKey()), escapar(entry.getValue()).replace("\n", "<br>"))).collect(Collectors.joining());
        String importe = datos.get("Importe");
        String colorEstado = exitoso ? "#166534" : "#B42318";
        String fondoEstado = exitoso ? "#ECFDF3" : "#FEF3F2";
        String html = """
                <!doctype html><html lang="es"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
                <body style="margin:0;padding:0;background:#F4F3F6;font-family:Arial,Helvetica,sans-serif;color:#352245">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#F4F3F6"><tr><td align="center" style="padding:24px 12px">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:600px;background:#FFFFFF;border:1px solid #DED8E7;border-radius:8px;overflow:hidden">
                <tr><td style="background:#352245;padding:26px 28px;border-bottom:4px solid #8864BD">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr>
                <td style="color:#FFFFFF;font-size:24px;font-weight:bold;letter-spacing:-0.4px">Gesto Pago</td>
                <td align="right" style="width:72px"><table role="presentation" cellspacing="0" cellpadding="0"><tr>
                <td width="38" height="38" style="width:38px;height:38px;border-radius:50%%;background:#8864BD">&nbsp;</td>
                <td width="22" valign="top"><table role="presentation" cellspacing="0" cellpadding="0"><tr><td width="16" height="16" style="width:16px;height:16px;border-radius:50%%;background:#B8A1D7;font-size:0;line-height:0">&nbsp;</td></tr></table></td>
                </tr></table></td></tr></table></td></tr>
                <tr><td style="padding:30px 28px 22px">
                <h1 style="margin:0 0 14px;font-size:24px;line-height:1.3;font-weight:600;color:#352245">Comprobante de pago</h1>
                <p style="margin:0 0 8px;font-size:15px;line-height:1.6">Hola, %s.</p>
                <p style="margin:0;color:#665B74;font-size:15px;line-height:1.6">%s</p></td></tr>
                <tr><td style="padding:0 28px 26px">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="border-top:1px solid #E5E1EB;border-bottom:1px solid #E5E1EB;background:#FAF8FC">
                <tr><td style="padding:22px 18px 10px;color:#665B74;font-size:13px">Importe de la operación</td></tr>
                <tr><td style="padding:0 18px 16px;font-size:32px;line-height:1.25;font-weight:bold;color:#352245">%s</td></tr>
                <tr><td style="padding:0 18px 22px"><span style="display:inline-block;padding:6px 12px;border-radius:4px;background:%s;color:%s;font-size:13px;font-weight:bold">%s</span></td></tr>
                </table></td></tr>
                <tr><td style="padding:0 28px 26px"><h2 style="margin:0 0 8px;font-size:17px;font-weight:600">Detalle de la operación</h2>
                <table width="100%%" cellspacing="0" cellpadding="0" style="border-collapse:collapse;font-size:14px;line-height:1.5;table-layout:fixed">%s</table></td></tr>
                %s
                <tr><td style="padding:20px 28px;background:#FAF8FC;border-top:1px solid #E5E1EB">
                <p style="margin:0 0 7px;color:#352245;font-size:13px;line-height:1.6">Puedes consultar esta operación en el historial de Gesto Pago.</p>
                <p style="margin:0;color:#665B74;font-size:12px;line-height:1.6">Conserva este correo como referencia. Este comprobante no es un comprobante fiscal.</p>
                </td></tr></table></td></tr></table></body></html>
                """.formatted(escapar(nombre),
                        exitoso ? "Tu pago se realizó correctamente." : "El pago no se completó. Consulta el motivo en el detalle de la operación.",
                        escapar(importe), fondoEstado, colorEstado, estado, filas, leyendaHtml);
        String texto = String.join(System.lineSeparator(), "Gesto Pago", "Hola, " + nombre + ".",
                "Comprobante de pago " + estado.toLowerCase(Locale.ROOT), "",
                datos.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                        .collect(Collectors.joining(System.lineSeparator())))
                + (leyenda.isEmpty() ? "" : System.lineSeparator().repeat(2) + leyenda);
        return new GestoPagoComprobanteCorreo(usuario.getCorreo(), asunto, html, texto);
    }

    private static void agregar(Map<String, String> datos, String campo, String valor) {
        if (valor != null && !valor.isBlank()) datos.put(campo, valor);
    }

    private static String escapar(String texto) {
        return texto == null ? "" : HtmlUtils.htmlEscape(texto, "UTF-8");
    }
}
