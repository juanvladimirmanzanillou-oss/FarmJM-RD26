package com.unev.farmjm.security;

import com.unev.farmjm.model.Rol;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.ServicioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias de la matriz de roles y permisos. Módulo: Roles de usuario. */
class PermisosTest {

    private static Usuario usuario(String rol, boolean activo) {
        return new Usuario(1, "Test", "Uno", "L-1", "test", "x", new Rol(1, rol, ""), activo);
    }

    @Test
    @DisplayName("UT-10 Permisos: el Administrador puede ver, crear, editar, eliminar y reportar en Usuarios")
    void administradorTodo() {
        Usuario admin = usuario(Permisos.ADMINISTRADOR, true);
        for (Accion a : Accion.values()) assertTrue(Permisos.puede(admin, Modulo.USUARIOS, a), a.name());
    }

    @Test
    @DisplayName("UT-11 Permisos: el Farmacéutico no accede a Usuarios ni elimina en Inventario")
    void farmaceuticoRestringido() {
        Usuario far = usuario(Permisos.FARMACEUTICO, true);
        assertFalse(Permisos.puede(far, Modulo.USUARIOS, Accion.VER));
        assertFalse(Permisos.puede(far, Modulo.INVENTARIO, Accion.ELIMINAR));
        assertTrue(Permisos.puede(far, Modulo.POS, Accion.CREAR));
    }

    @Test
    @DisplayName("UT-12 Permisos: el Supervisor crea y edita inventario, pero no elimina")
    void supervisorInventario() {
        Usuario sup = usuario(Permisos.SUPERVISOR, true);
        assertTrue(Permisos.puede(sup, Modulo.INVENTARIO, Accion.CREAR));
        assertTrue(Permisos.puede(sup, Modulo.INVENTARIO, Accion.EDITAR));
        assertFalse(Permisos.puede(sup, Modulo.INVENTARIO, Accion.ELIMINAR));
    }

    @Test
    @DisplayName("UT-13 Permisos: exigir() lanza ServicioException cuando el rol no tiene el permiso")
    void exigirLanzaExcepcion() {
        ServicioException e = assertThrows(ServicioException.class,
                () -> Permisos.exigir(usuario(Permisos.FARMACEUTICO, true), Modulo.USUARIOS, Accion.CREAR));
        assertTrue(e.getMessage().contains("no tiene permiso"));
        assertDoesNotThrow(() -> Permisos.exigir(usuario(Permisos.ADMINISTRADOR, true), Modulo.USUARIOS, Accion.CREAR));
    }

    @Test
    @DisplayName("UT-14 Permisos: un usuario inactivo, nulo o con rol desconocido no tiene ningún permiso")
    void casosLimite() {
        assertFalse(Permisos.puede(usuario(Permisos.ADMINISTRADOR, false), Modulo.DASHBOARD, Accion.VER));
        assertFalse(Permisos.puede((Usuario) null, Modulo.DASHBOARD, Accion.VER));
        assertFalse(Permisos.puede(usuario("Invitado", true), Modulo.DASHBOARD, Accion.VER));
    }
}
