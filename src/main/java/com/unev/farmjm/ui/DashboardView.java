package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.dao.DashboardDAO.Movimiento;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.service.DashboardData;
import com.unev.farmjm.service.DashboardData.Kpi;
import com.unev.farmjm.service.DashboardService;
import com.unev.farmjm.util.Async;
import com.unev.farmjm.util.Fmt;
import javafx.beans.property.SimpleStringProperty;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.function.Function;

/** Dashboard profesional con información real filtrada según los permisos del usuario. */
public class DashboardView extends ScrollPane implements Refrescable {

    private final DashboardService servicio = new DashboardService();
    private final Label subtitulo = Ui.label("", "muted");
    private final ProgressIndicator progreso = new ProgressIndicator();
    private final Label lblError = Ui.label("", "error-text");
    private final Rejilla kpis = new Rejilla(4, 2, 1);
    private final ObservableList<Movimiento> movimientos = FXCollections.observableArrayList();
    private final VBox panelVentas = new VBox(10);
    private final VBox panelAlertas = new VBox(10);
    private final Map<String, Node> secciones = new HashMap<>();
    private VBox contenido;

    public DashboardView() {
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        progreso.setPrefSize(20, 20);
        progreso.setVisible(false);

        Button actualizar = Ui.boton("↻", "secondary-btn", this::refrescar);
        actualizar.setTooltip(new Tooltip("Actualizar datos"));
        actualizar.setAccessibleText("Actualizar datos del dashboard");
        HBox encabezado = new HBox(12, new VBox(4, Ui.label(saludo(), "dashboard-greeting"), subtitulo), Ui.espacio(), progreso, actualizar);
        encabezado.setAlignment(Pos.CENTER_LEFT);

        panelVentas.getStyleClass().addAll("panel", "dashboard-panel");
        panelAlertas.getStyleClass().addAll("panel", "dashboard-panel");
        panelVentas.setPadding(new Insets(18));
        panelAlertas.setPadding(new Insets(18));
        Rejilla analitica = new Rejilla(2, 1, 1);
        analitica.setNodos(List.of(panelVentas, panelAlertas));

        TableView<Movimiento> tabla = new TableView<>(movimientos);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getColumns().add(col("Fecha y hora", m -> Fmt.fechaHora(m.fecha())));
        tabla.getColumns().add(col("Usuario", m -> Permisos.esVisitante(Estado.usuario) ? "Personal de farmacia" : m.usuario()));
        tabla.getColumns().add(col("Módulo", Movimiento::modulo));
        tabla.getColumns().add(col("Acción", m -> Permisos.esVisitante(Estado.usuario) ? "Actividad registrada" : m.accion()));
        tabla.setPrefHeight(285);
        tabla.setMinHeight(240);
        tabla.setPlaceholder(new Label("Sin actividad reciente"));
        Responsive.columnasPrincipales(tabla, "Módulo", "Acción");

        HBox tituloResumen = bloqueTitulo("Resumen", "Indicadores del sistema");
        HBox tituloActividad = bloqueTitulo("Actividad reciente", "Últimos movimientos registrados");
        contenido = new VBox(18,
                encabezado,
                tituloResumen, kpis,
                analitica,
                tituloActividad, tabla,
                lblError);
        secciones.put("resumen", encabezado);
        secciones.put("ventas", kpis);
        secciones.put("inventario", panelAlertas);
        secciones.put("actividad", tabla);
        contenido.setPadding(new Insets(10, 10, 24, 10));
        setContent(contenido);
    }

    /** Desplaza el contenido a la sección elegida desde el menú superior Inicio. */
    public void irASeccion(String clave) {
        Node objetivo = secciones.get(clave);
        if (objetivo == null) return;
        Platform.runLater(() -> {
            contenido.applyCss();
            contenido.layout();
            double maximo = contenido.getLayoutBounds().getHeight() - getViewportBounds().getHeight();
            if (maximo <= 0) {
                setVvalue(0);
                return;
            }
            double y = objetivo.getBoundsInParent().getMinY();
            setVvalue(Math.max(0, Math.min(1, y / maximo)));
        });
    }

    private HBox bloqueTitulo(String titulo, String descripcion) {
        return new HBox(8, new VBox(3, Ui.label(titulo, "dashboard-section-title"), Ui.label(descripcion, "dashboard-section-subtitle")));
    }

    private String saludo() {
        int hora = LocalTime.now().getHour();
        String franja = hora < 12 ? "Buenos días" : hora < 19 ? "Buenas tardes" : "Buenas noches";
        return franja + (Estado.usuario == null ? "" : ", " + Estado.usuario.getNombre());
    }

    @Override
    public void refrescar() {
        progreso.setVisible(true);
        lblError.setText("");
        Async.run(() -> servicio.cargar(Estado.usuario), this::mostrar, ex -> {
            progreso.setVisible(false);
            lblError.setText(Async.mensaje(ex));
        });
    }

    private void mostrar(DashboardData d) {
        progreso.setVisible(false);
        subtitulo.setText(d.subtitulo());
        List<Node> tarjetas = new ArrayList<>();
        for (Kpi k : d.kpis()) {
            FontIcon icon = new FontIcon(iconoKpi(k));
            icon.setIconSize(20);
            icon.getStyleClass().add("dashboard-kpi-icon");
            HBox fila = new HBox(10, icon, Ui.label(k.etiqueta(), "kpi-label"));
            fila.setAlignment(Pos.CENTER_LEFT);
            VBox t = new VBox(12, fila, Ui.label(k.valor(), "kpi-value"));
            t.getStyleClass().add("kpi-card");
            t.getStyleClass().add("dashboard-kpi");
            if (!"normal".equals(k.nivel())) t.getStyleClass().add("kpi-" + k.nivel());
            t.setMinHeight(94);
            tarjetas.add(t);
        }
        kpis.setNodos(tarjetas);

        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setForceZeroInRange(true);
        LineChart<String, Number> chart = new LineChart<>(x, y);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.setPrefHeight(280);
        chart.setMinHeight(230);
        chart.getStyleClass().add("dashboard-line-chart");
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        for (Map.Entry<String, Double> e : d.barras().entrySet())
            serie.getData().add(new XYChart.Data<>(e.getKey(), e.getValue()));
        chart.getData().add(serie);
        panelVentas.getChildren().setAll(
                bloqueTitulo(d.tituloBarras(), "Tendencia de los últimos siete días"), chart);

        List<Kpi> alertas = d.kpis().stream().filter(k -> "warn".equals(k.nivel()) || "bad".equals(k.nivel())).toList();
        VBox listaAlertas = new VBox(9);
        if (alertas.isEmpty()) {
            listaAlertas.getChildren().add(alerta("Todo en orden", "No hay indicadores críticos", "ok"));
        } else {
            alertas.stream().limit(5).forEach(k -> listaAlertas.getChildren().add(
                    alerta(k.etiqueta(), k.valor(), "bad".equals(k.nivel()) ? "bad" : "warn")));
        }
        panelAlertas.getChildren().setAll(bloqueTitulo("Alertas y atención", "Indicadores que requieren seguimiento"), listaAlertas);
        movimientos.setAll(d.movimientos());

        entrada(kpis, 55);
        entrada(panelVentas, 100);
        entrada(panelAlertas, 145);
    }

    private void entrada(Node nodo, double retrasoMs) {
        FadeTransition fade = new FadeTransition(javafx.util.Duration.millis(300), nodo);
        fade.setFromValue(0.35);
        fade.setToValue(1);
        TranslateTransition subir = new TranslateTransition(javafx.util.Duration.millis(300), nodo);
        subir.setFromY(9);
        subir.setToY(0);
        subir.setDelay(javafx.util.Duration.millis(retrasoMs));
        fade.setDelay(javafx.util.Duration.millis(retrasoMs));
        new ParallelTransition(fade, subir).play();
    }

    private Node alerta(String titulo, String valor, String nivel) {
        FontIcon icon = new FontIcon("bad".equals(nivel) ? "mdi2a-alert-circle-outline" :
                "warn".equals(nivel) ? "mdi2a-alert-outline" : "mdi2c-check-circle-outline");
        icon.setIconSize(19);
        HBox fila = new HBox(10, icon, new VBox(3, Ui.label(titulo, "dashboard-alert-title"), Ui.label(valor, "dashboard-alert-value")));
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().addAll("dashboard-alert", "dashboard-alert-" + nivel);
        fila.setPadding(new Insets(11));
        return fila;
    }

    private String iconoKpi(Kpi k) {
        String t = k.etiqueta().toLowerCase();
        if (t.contains("venta")) return "mdi2c-cash-multiple";
        if (t.contains("factura")) return "mdi2f-file-document-outline";
        if (t.contains("stock")) return "mdi2a-alert-outline";
        if (t.contains("vencer")) return "mdi2c-calendar-clock";
        if (t.contains("usuario")) return "mdi2a-account-group-outline";
        if (t.contains("acceso")) return "mdi2s-shield-alert-outline";
        if (t.contains("cliente")) return "mdi2a-account-multiple-outline";
        return "mdi2p-pill";
    }

    private TableColumn<Movimiento, String> col(String titulo, Function<Movimiento, String> f) {
        TableColumn<Movimiento, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }
}
