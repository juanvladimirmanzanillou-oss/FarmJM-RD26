package com.unev.farmjm.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del enmascarado de datos del modo demostración. */
class OcultarTest {

    @Test
    @DisplayName("UT-OCU-1 Se enmascaran usuario, correo, documento y teléfono")
    void mascaras() {
        assertEquals("ca***", Ocultar.usuario("cajero1"));
        assertEquals("a***@correo.com", Ocultar.email("ana@correo.com"));
        assertEquals("***789", Ocultar.documento("00112345789"));
        assertEquals("***-***-4567", Ocultar.telefono("809-555-4567"));
        assertEquals("", Ocultar.email(null));
        assertEquals("", Ocultar.telefono("  "));
    }

    @Test
    @DisplayName("UT-OCU-2 Los nombres de usuario dentro de un texto se reemplazan como palabras completas")
    void reemplazaUsuariosEnTexto() {
        List<String> nombres = List.of("admin", "cajero1");
        assertEquals("Creó el usuario ca*** con rol Cajero", Ocultar.sinUsuarios("Creó el usuario cajero1 con rol Cajero", nombres));
        assertEquals("administración", Ocultar.sinUsuarios("administración", nombres));
        assertEquals("ad*** inició sesión", Ocultar.sinUsuarios("admin inició sesión", nombres));
    }
}
