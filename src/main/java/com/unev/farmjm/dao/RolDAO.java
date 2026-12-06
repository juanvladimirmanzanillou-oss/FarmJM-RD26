package com.unev.farmjm.dao;

import com.unev.farmjm.db.ConexionBD;
import com.unev.farmjm.model.Rol;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class RolDAO {

    /** Adds the standard roles without changing existing users or role records. */
    public void asegurarRolesBase() throws SQLException {
        String[][] base = {
                {"Administrador", "Administración completa del sistema"},
                {"Supervisor", "Supervisa ventas, inventario, caja y reportes"},
                {"Farmacéutico", "Gestiona ventas, clientes, recetas y atención farmacéutica"},
                {"Cajero", "Realiza ventas y operaciones de caja autorizadas"},
                {"Encargado de Inventario", "Gestiona medicamentos, lotes, compras y ajustes de existencias"},
                {"Auditor", "Consulta reportes, indicadores y bitácoras sin modificar operaciones"},
                {"Auxiliar de Farmacia", "Consulta medicamentos, clientes y recetas para apoyo de mostrador"}
        };
        String sql = "INSERT INTO rol (nombre, descripcion) SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre = ?)";
        try (Connection con = ConexionBD.getConexion(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (String[] rol : base) {
                ps.setString(1, rol[0]); ps.setString(2, rol[1]); ps.setString(3, rol[0]); ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<Rol> listar() throws SQLException {
        List<Rol> l = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement("SELECT id_rol, nombre, descripcion FROM rol ORDER BY id_rol");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) l.add(new Rol(rs.getInt(1), rs.getString(2), rs.getString(3)));
        }
        return l;
    }
}
