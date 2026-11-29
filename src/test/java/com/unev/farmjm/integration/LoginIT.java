package com.unev.farmjm.integration;

import com.unev.farmjm.dao.BitacoraDAO;
import com.unev.farmjm.dao.UsuarioDAO;
import com.unev.farmjm.model.Rol;
import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.AuthException;
import com.unev.farmjm.service.AuthService;
import com.unev.farmjm.service.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integración: servicio de autenticación -> DAO -> MySQL. Crea un usuario de prueba propio (no toca los usuarios sembrados)
 * y lo elimina al terminar.
 */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class LoginIT {

    private final AuthService auth = new AuthService();
    private String username;

    @BeforeEach
    void crearUsuarioDePrueba() throws Exception {
        username = "it_login_" + (System.nanoTime() % 1_000_000);
        Usuario admin = Bd.usuario("admin");
        Rol farmaceutico = new UsuarioService().roles(admin).stream().filter(r -> r.getNombre().equals("Farmacéutico")).findFirst().orElseThrow();
        Usuario u = new Usuario();
        u.setNombre("Usuario");
        u.setApellido("Prueba");
        u.setUsername(username);
        u.setRol(farmaceutico);
        u.setActivo(true);
        new UsuarioService().crear(admin, u, "Clave1234");
    }

    @AfterEach
    void limpiar() {
        Bd.ejecutar("DELETE FROM bitacora_acceso WHERE username = ?", username);
        Bd.ejecutar("DELETE FROM log_actividad WHERE accion LIKE ?", "%" + username + "%");
        Bd.ejecutar("DELETE FROM usuario WHERE username = ?", username);
    }

    @Test
    @DisplayName("IT-02 Login: usuario válido -> contraseña BCrypt correcta -> se devuelve el usuario con su rol")
    void loginCorrecto() {
        Usuario u = auth.primerFactor(username, "Clave1234");
        assertEquals(username, u.getUsername());
        assertEquals("Farmacéutico", u.getRol().getNombre());
        assertTrue(u.getClave().startsWith("$2"), "la contraseña debe estar guardada con hash BCrypt");
    }

    @Test
    @DisplayName("IT-03 Login: 3 contraseñas incorrectas -> bloqueo temporal guardado en la BD y registro en la bitácora")
    void bloqueoTrasTresIntentos() throws Exception {
        AuthException primero = assertThrows(AuthException.class, () -> auth.primerFactor(username, "mala1"));
        assertTrue(primero.getMessage().contains("Intento 1 de 3"));
        assertThrows(AuthException.class, () -> auth.primerFactor(username, "mala2"));
        AuthException tercero = assertThrows(AuthException.class, () -> auth.primerFactor(username, "mala3"));
        assertTrue(tercero.volverAlLogin());

        Usuario enBd = new UsuarioDAO().buscarPorUsername(username);
        assertNotNull(enBd.getBloqueadoHasta(), "la cuenta debe quedar bloqueada en la base de datos");

        AuthException bloqueada = assertThrows(AuthException.class, () -> auth.primerFactor(username, "Clave1234"));
        assertTrue(bloqueada.getMessage().contains("bloqueada"), "incluso con la clave correcta, la cuenta bloqueada se rechaza");

        long fallidos = new BitacoraDAO().recientes(200).stream()
                .filter(a -> a.usuario().equals(username) && a.resultado().equals("FALLIDO")).count();
        assertTrue(fallidos >= 3, "deben quedar al menos 3 intentos fallidos en la bitácora, hay " + fallidos);
    }
}
