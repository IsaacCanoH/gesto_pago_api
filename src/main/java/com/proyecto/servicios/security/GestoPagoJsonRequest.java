package com.proyecto.servicios.security;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

public final class GestoPagoJsonRequest extends HttpServletRequestWrapper {
    private final byte[] contenido;

    public GestoPagoJsonRequest(HttpServletRequest request, byte[] contenido) {
        super(request);
        this.contenido = contenido;
    }

    @Override
    public ServletInputStream getInputStream() {
        var entrada = new ByteArrayInputStream(contenido);
        return new ServletInputStream() {
            @Override public int read() { return entrada.read(); }
            @Override public int read(byte[] bytes, int offset, int length) { return entrada.read(bytes, offset, length); }
            @Override public boolean isFinished() { return entrada.available() == 0; }
            @Override public boolean isReady() { return true; }
            @Override public void setReadListener(ReadListener listener) {
                try {
                    if (!isFinished()) listener.onDataAvailable();
                    if (isFinished()) listener.onAllDataRead();
                } catch (IOException exception) {
                    listener.onError(exception);
                }
            }
        };
    }

    @Override
    public BufferedReader getReader() {
        return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }
}
