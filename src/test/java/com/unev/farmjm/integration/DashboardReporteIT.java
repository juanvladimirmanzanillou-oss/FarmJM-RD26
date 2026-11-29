package com.unev.farmjm.integration;

import com.unev.farmjm.model.Usuario;
import com.unev.farmjm.service.DashboardData;
import com.unev.farmjm.service.DashboardService;
import com.unev.farmjm.service.ReporteService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Integración: consultas del dashboard y generación del reporte PDF según el rol (servicio -> DAO -> MySQL -> OpenPDF). */
@EnabledIfEnvironmentVariable(named = "FARMJM_IT", matches = "true")
class DashboardReporteIT {

    @Test
    @DisplayName("IT-07 Dashboard: cada rol recibe al menos 4 KPI y los dos gráficos con datos reales")
    void dashboardPorRol() {
        DashboardService servicio = new DashboardService();
        for (String username : new String[]{"admin", "supervisor", "jrodriguez"}) {
            DashboardData d = servicio.cargar(Bd.usuario(username));
            assertTrue(d.kpis().size() >= 4, username + ": KPI = " + d.kpis().size());
            assertEquals(7, d.barras().size(), username + ": deben ser 7 días");
            assertFalse(d.pastel().isEmpty(), username + ": el gráfico de pastel debe tener datos");
        }
        assertTrue(servicio.cargar(Bd.usuario("admin")).kpis().size() > servicio.cargar(Bd.usuario("jrodriguez")).kpis().size(),
                "el administrador ve más indicadores que el farmacéutico");
    }

    @Test
    @DisplayName("IT-08 Reporte: se genera un PDF válido para cada rol y el contenido crece con los permisos del rol")
    void reportePorRol(@TempDir File carpeta) throws Exception {
        ReporteService servicio = new ReporteService();
        long[] tamanos = new long[3];
        String[] usuarios = {"jrodriguez", "supervisor", "admin"};
        for (int i = 0; i < usuarios.length; i++) {
            Usuario u = Bd.usuario(usuarios[i]);
            File pdf = new File(carpeta, usuarios[i] + ".pdf");
            servicio.generarPdf(u, LocalDate.now().minusDays(30), LocalDate.now(), pdf);
            byte[] cabecera = Files.readAllBytes(pdf.toPath());
            assertEquals("%PDF", new String(cabecera, 0, 4), "debe ser un PDF válido");
            tamanos[i] = pdf.length();
        }
        assertTrue(tamanos[0] < tamanos[1] && tamanos[1] < tamanos[2],
                "farmacéutico < supervisor < administrador, pero fue " + java.util.Arrays.toString(tamanos));
    }
}
