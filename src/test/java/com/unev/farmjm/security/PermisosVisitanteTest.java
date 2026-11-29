package com.unev.farmjm.security;

import com.unev.farmjm.model.Rol;
import com.unev.farmjm.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas unitarias del rol Visitante (modo demostración de la versión web): ve todo, no modifica nada. */
class PermisosVisitanteTest {

    private static Usuario visitante() {
        return new Usuario(0, "Visitante", "(demo)", "", "visitante", "", new Rol(0, Permisos.VISITANTE, ""), true);
    }

    @Test
    @DisplayName("UT-VIS-1 El Visitante puede ver todos los módulos del sistema")
    void veTodosLosModulos() {
        Usuario v = visitante();
        for (Modulo m : Modulo.values()) assertTrue(Permisos.puede(v, m, Accion.VER), m.name());
    }

    @Test
    @DisplayName("UT-VIS-2 El Visitante no puede crear, editar ni eliminar en ningún módulo")
    void nuncaModifica() {
        Usuario v = visitante();
        for (Modulo m : Modulo.values()) {
            assertFalse(Permisos.puede(v, m, Accion.CREAR), m + " CREAR");
            assertFalse(Permisos.puede(v, m, Accion.EDITAR), m + " EDITAR");
            assertFalse(Permisos.puede(v, m, Accion.ELIMINAR), m + " ELIMINAR");
        }
    }

    @Test
    @DisplayName("UT-VIS-3 El Visitante solo puede reportar en Reportes")
    void soloReportaEnReportes() {
        Usuario v = visitante();
        assertTrue(Permisos.puede(v, Modulo.REPORTES, Accion.REPORTAR));
        for (Modulo m : Modulo.values()) {
            if (m != Modulo.REPORTES) assertFalse(Permisos.puede(v, m, Accion.REPORTAR), m.name());
        }
    }

    @Test
    @DisplayName("UT-VIS-4 Solo es visitante la sesión sin id de usuario y con el rol Visitante")
    void identificacionDelVisitante() {
        assertTrue(Permisos.esVisitante(visitante()));
        Usuario conId = new Usuario(7, "Ana", "Pérez", "", "ana", "", new Rol(9, Permisos.VISITANTE, ""), true);
        assertFalse(Permisos.esVisitante(conId));
        assertFalse(Permisos.esVisitante(null));
    }
}
