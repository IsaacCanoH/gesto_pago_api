package com.proyecto.servicios.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
public class GestoPagoRegistroCorreoRenderer {
    public String crear(String codigo) {
        return """
                <!doctype html><html lang="es"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
                <body style="margin:0;background:#F4F3F6;font-family:Arial,Helvetica,sans-serif;color:#352245">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr><td align="center" style="padding:24px 12px">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:600px;background:#FFFFFF;border:1px solid #DED8E7;border-radius:8px;overflow:hidden">
                <tr><td style="background:#352245;padding:26px 28px;border-bottom:4px solid #8864BD">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr>
                <td style="color:#FFFFFF;font-size:24px;font-weight:bold;letter-spacing:-0.4px">Gesto Pago</td>
                <td align="right" style="width:72px"><table role="presentation" cellspacing="0" cellpadding="0"><tr>
                <td width="38" height="38" style="width:38px;height:38px;border-radius:50%%;background:#8864BD">&nbsp;</td>
                <td width="22" valign="top"><table role="presentation" cellspacing="0" cellpadding="0"><tr><td width="16" height="16" style="width:16px;height:16px;border-radius:50%%;background:#B8A1D7;font-size:0;line-height:0">&nbsp;</td></tr></table></td>
                </tr></table></td></tr></table></td></tr>
                <tr><td style="padding:30px 28px"><h1 style="margin:0 0 16px;font-size:24px;line-height:1.3">Verifica tu correo</h1>
                <p style="margin:0 0 24px;font-size:15px;line-height:1.6;color:#665B74">Ingresa este código en el formulario para continuar con tu registro en Gesto Pago.</p>
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"><tr><td align="center" style="background:#FAF8FC;border:1px solid #E5E1EB;padding:24px 12px;color:#624092;font-size:32px;letter-spacing:7px;font-weight:bold">%s</td></tr></table>
                <p style="margin:20px 0 0;font-size:14px;color:#665B74;line-height:1.6">El código vence en cinco minutos y solo puede verificarse una vez. No lo compartas con otras personas.</p></td></tr>
                <tr><td style="background:#FAF8FC;border-top:1px solid #E5E1EB;padding:20px 28px;font-size:12px;color:#665B74;line-height:1.6">Si no solicitaste este registro, ignora este correo. No se creará una cuenta solo por recibir este mensaje.</td></tr>
                </table></td></tr></table></body></html>
                """.formatted(HtmlUtils.htmlEscape(codigo));
    }
}
