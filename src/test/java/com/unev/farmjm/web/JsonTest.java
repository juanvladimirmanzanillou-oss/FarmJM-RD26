package com.unev.farmjm.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del lector/escritor JSON de la API web. Módulo: Versión web. */
class JsonTest {

    @Test
    @DisplayName("UT-21 JSON: lee un objeto con texto, número, booleano, nulo y lista")
    void leeObjeto() {
        Map<String, Object> m = Json.objeto("{\"usuario\":\"admin\",\"stock\":12,\"activo\":true,\"nota\":null,\"ids\":[1,2]}");
        assertEquals("admin", Json.str(m, "usuario"));
        assertEquals(12, Json.entero(m, "stock"));
        assertTrue(Json.bool(m, "activo"));
        assertNull(m.get("nota"));
        assertEquals(List.of(1.0, 2.0), m.get("ids"));
    }

    @Test
    @DisplayName("UT-22 JSON: al escribir se escapan comillas y saltos de línea, y se puede volver a leer")
    void escribeConEscapes() {
        String json = Json.write(Map.of("texto", "dijo \"hola\"\nfin"));
        assertEquals("{\"texto\":\"dijo \\\"hola\\\"\\nfin\"}", json);
        assertEquals("dijo \"hola\"\nfin", Json.str(Json.objeto(json), "texto"));
    }

    @ParameterizedTest(name = "UT-23 JSON: se rechaza el texto inválido [{0}]")
    @ValueSource(strings = {"{\"a\":", "{a:1}", "[1,2", "texto suelto"})
    void rechazaJsonInvalido(String texto) {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(texto));
    }
}
