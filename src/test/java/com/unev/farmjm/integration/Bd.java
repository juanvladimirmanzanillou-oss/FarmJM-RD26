package com.unev.farmjm.integration;

import com.unev.farmjm.dao.UsuarioDAO;
import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Utilidades de las pruebas de integración: usuarios sembrados y limpieza de los datos que crea cada prueba. */
final class Bd {

    private Bd() { }

    static Usuario usuario(String username) {
        try {
            Usuario u = new UsuarioDAO().buscarPorUsername(username);
            if (u == null) throw new IllegalStateException("Falta el usuario sembrado: " + username + ". ¿Se importó el script SQL?");
            return u;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el usuario " + username, e);
        }
    }

    /** Ejecuta un UPDATE o DELETE de limpieza con PreparedStatement. */
    static void ejecutar(String sql, Object... params) {
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Falló la limpieza: " + sql, e);
        }
    }

    static int contar(String sql, Object... params) {
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falló la consulta: " + sql, e);
        }
    }
}
