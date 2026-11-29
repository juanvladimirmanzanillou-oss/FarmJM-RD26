package com.unev.farmjm.integration;

import com.unev.farmjm.db.ConexionBD;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba de integración: aplicación -> pool HikariCP -> MySQL. Requiere FARMJM_IT=true y una base con el script importado. */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class ConexionBdIT {

    @Test
    @DisplayName("IT-01 Conexión: el pool abre una conexión y la base contiene las 26 tablas del esquema")
    void conectaYTieneElEsquema() throws Exception {
        try (Connection con = ConexionBD.getConexion()) {
            assertNotNull(con);
            assertTrue(con.isValid(5));
        }
        assertEquals(26, Bd.contar("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()"));
    }
}
