package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.model.*;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Módulo de Recetas Médicas y Controlados (Libro de Drogas y Psicotrópicos).
 * Funcionalidad de grandes sucursales farmacéuticas: registro de recetas, validación de exequátur médico
 * y control especial de sustancias reguladas (Salud Pública / DNCD).
 */
public class RecetasView extends VBox implements Refrescable {

    private final FilteredList<Receta> filtrados = new FilteredList<>(Estado.recetas, r -> true);
    private final TableView<Receta> tabla = new TableView<>();
    private final TextField filtroTexto = new TextField();
    private final ComboBox<String> filtroTipo = new ComboBox<>();
    private final Label statTotal = Ui.label("0", "stat");
    private final Label statControladas = Ui.label("0", "stat");
    private final Label statEstandar = Ui.label("0", "stat");

    public RecetasView() {
        setSpacing(14);
        tabla.setItems(filtrados);

        Rejilla stats = new Rejilla(3, 3, 1);
        stats.setNodos(List.of(
                stat("Total Recetas Registradas", statTotal),
                stat("Controlados / Psicotrópicos (DNCD)", statControladas),
                stat("Recetas Estándar", statEstandar)
        ));

        Button btnNueva = Ui.boton("＋ Registrar receta médica", "primary-btn", this::abrirFormularioReceta);
        boolean puedeCrear = Permisos.puede(Estado.usuario, Modulo.RECETAS, Accion.CREAR);
        btnNueva.setVisible(puedeCrear);
        btnNueva.setManaged(puedeCrear);
        filtroTipo.getItems().setAll("Todas las recetas", "Solo controlados (Psicotrópicos)", "Recetas estándar");
        filtroTipo.getSelectionModel().selectFirst();
        filtroTipo.getStyleClass().add("combo-clean");
        filtroTipo.setOnAction(e -> aplicarFiltros());

        filtroTexto.setPromptText("Buscar por médico, exequátur, paciente o medicamento...");
        filtroTexto.getStyleClass().add("search");
        HBox.setHgrow(filtroTexto, Priority.ALWAYS);
        filtroTexto.textProperty().addListener((o, a, b) -> aplicarFiltros());

        HBox barra = new HBox(12, btnNueva, filtroTipo, filtroTexto);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.getStyleClass().add("toolbar");

        configurarTabla();

        getChildren().addAll(
                Ui.label("Recetas Médicas y Libro de Controlados", "h1"),
                Ui.label("Control de prescripciones, exequátur médico y dispensación de sustancias controladas según regulaciones sanitarias.", "muted"),
                stats,
                barra,
                tabla
        );
        refrescar();
    }

    private void configurarTabla() {
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getColumns().add(col("N.º receta", r -> "REC-" + r.getIdReceta()));
        tabla.getColumns().add(col("Fecha", r -> r.getFecha().toString()));
        tabla.getColumns().add(col("Médico prescriptor", r -> r.getMedico().getNombre()));
        tabla.getColumns().add(col("Exequátur", r -> r.getMedico().getExequatur()));
        tabla.getColumns().add(col("Especialidad", r -> r.getMedico().getEspecialidad() == null ? "-" : r.getMedico().getEspecialidad()));
        tabla.getColumns().add(col("Paciente / Afiliado", r -> r.getCliente().getNombre()));
        tabla.getColumns().add(col("Medicamento", r -> r.getDetalles().isEmpty() ? "-" : r.getDetalles().get(0).getMedicamento().getNombre()));
        tabla.getColumns().add(col("Cant.", r -> r.getDetalles().isEmpty() ? "-" : String.valueOf(r.getDetalles().get(0).getCantidad())));
        tabla.getColumns().add(col("Indicaciones", r -> r.getDetalles().isEmpty() ? "-" : r.getDetalles().get(0).getIndicaciones()));
        tabla.getColumns().add(col("Tipo de control", r -> r.isControlada() ? "CONTROLADO (DNCD)" : "Receta estándar"));
        Responsive.columnasPrincipales(tabla, "Paciente / Afiliado", "Medicamento", "Tipo de control");
        VBox.setVgrow(tabla, Priority.ALWAYS);
    }

    private void abrirFormularioReceta() {
        Dialog<Receta> dialog = new Dialog<>();
        dialog.setTitle("Registrar receta médica");
        dialog.setHeaderText("Captura de prescripción médica y validación de exequátur oficial.");
        ButtonType guardar = new ButtonType("Registrar receta", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);
        ThemeManager.aplicar(dialog.getDialogPane());

        TextField txtMedico = new TextField(); txtMedico.setPromptText("Ej.: Dra. Carmen Rosario");
        TextField txtExequatur = new TextField(); txtExequatur.setPromptText("Ej.: 15842-MED");
        TextField txtEspecialidad = new TextField(); txtEspecialidad.setPromptText("Ej.: Medicina Interna / Cardiología");
        TextField txtPaciente = new TextField(); txtPaciente.setPromptText("Nombre del paciente");
        TextField txtDoc = new TextField(); txtDoc.setPromptText("Cédula o documento del paciente");

        ComboBox<Medicamento> cmbMed = new ComboBox<>(Estado.medicamentos);
        cmbMed.setPromptText("Seleccione medicamento...");
        cmbMed.setMaxWidth(Double.MAX_VALUE);
        TextField txtCantidad = new TextField("1");
        TextField txtIndicaciones = new TextField(); txtIndicaciones.setPromptText("Ej.: 1 cada 12 horas por 7 días");
        CheckBox chkControlado = new CheckBox("Medicamento Controlado (Requiere retención física de receta para libro oficial)");

        cmbMed.setOnAction(e -> {
            Medicamento m = cmbMed.getValue();
            if (m != null && (m.isControlado() || m.isRequiereReceta())) {
                chkControlado.setSelected(m.isControlado());
            }
        });

        Label error = Ui.label("", "error-text");

        GridPane g = new GridPane();
        g.setHgap(12); g.setVgap(8);
        campo(g, 0, 0, "MÉDICO PRESCRIPTOR *", txtMedico);
        campo(g, 1, 0, "EXEQUÁTUR OFICIAL *", txtExequatur);
        campo(g, 0, 1, "ESPECIALIDAD MÉDICA", txtEspecialidad);
        campo(g, 1, 1, "NOMBRE DEL PACIENTE *", txtPaciente);
        campo(g, 0, 2, "CÉDULA / IDENTIFICACIÓN", txtDoc);
        campo(g, 1, 2, "MEDICAMENTO *", cmbMed);
        campo(g, 0, 3, "CANTIDAD PRESCRITA", txtCantidad);
        campo(g, 1, 3, "INDICACIONES TERAPÉUTICAS", txtIndicaciones);

        VBox content = new VBox(12, g, chkControlado, error);
        content.setPrefWidth(580);
        dialog.getDialogPane().setContent(content);

        Node btnOk = dialog.getDialogPane().lookupButton(guardar);
        btnOk.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            if (txtMedico.getText().isBlank() || txtExequatur.getText().isBlank() || txtPaciente.getText().isBlank() || cmbMed.getValue() == null) {
                event.consume();
                error.setText("Complete los campos obligatorios: Médico, Exequátur, Paciente y Medicamento.");
                return;
            }
            int cant;
            try { cant = Integer.parseInt(txtCantidad.getText().trim()); if (cant <= 0) throw new Exception(); }
            catch (Exception ex) { event.consume(); error.setText("La cantidad debe ser un número entero mayor que cero."); return; }

            Medico m = new Medico(0, txtMedico.getText().trim(), txtExequatur.getText().trim(), txtEspecialidad.getText().trim());
            Cliente c = new Cliente(0, txtPaciente.getText().trim(), txtDoc.getText().trim(), "", "");
            Receta r = new Receta(Estado.recetas.size() + 1001, m, c, LocalDate.now(), chkControlado.isSelected());
            r.agregarDetalle(new DetalleReceta(1, cmbMed.getValue(), cant, txtIndicaciones.getText().trim()));

            Estado.recetas.add(0, r);
            refrescar();
            Ui.info("Receta registrada", "Se registró la receta médica REC-" + r.getIdReceta()
                    + (r.isControlada() ? " en el Libro de Controlados (DNCD)." : "."));
        });

        dialog.showAndWait();
    }

    private void campo(GridPane g, int col, int fila, String titulo, Node control) {
        VBox v = new VBox(4, Ui.label(titulo, "field-label"), control);
        g.add(v, col, fila);
    }

    private void aplicarFiltros() {
        String q = filtroTexto.getText() == null ? "" : filtroTexto.getText().trim().toLowerCase(Locale.ROOT);
        String tipo = filtroTipo.getValue();
        filtrados.setPredicate(r -> {
            boolean coincideTipo = tipo == null || "Todas las recetas".equals(tipo)
                    || ("Solo controlados (Psicotrópicos)".equals(tipo) && r.isControlada())
                    || ("Recetas estándar".equals(tipo) && !r.isControlada());
            if (!coincideTipo) return false;
            if (q.isEmpty()) return true;
            String med = r.getDetalles().isEmpty() ? "" : r.getDetalles().get(0).getMedicamento().getNombre().toLowerCase(Locale.ROOT);
            return r.getMedico().getNombre().toLowerCase(Locale.ROOT).contains(q)
                    || (r.getMedico().getExequatur() != null && r.getMedico().getExequatur().toLowerCase(Locale.ROOT).contains(q))
                    || r.getCliente().getNombre().toLowerCase(Locale.ROOT).contains(q)
                    || med.contains(q);
        });
    }

    @Override
    public void refrescar() {
        statTotal.setText(String.valueOf(Estado.recetas.size()));
        statControladas.setText(String.valueOf(Estado.recetas.stream().filter(Receta::isControlada).count()));
        statEstandar.setText(String.valueOf(Estado.recetas.stream().filter(r -> !r.isControlada()).count()));
        aplicarFiltros();
        tabla.refresh();
    }

    public void irASeccion(String seccion) {
        if ("controlados".equalsIgnoreCase(seccion)) {
            filtroTipo.setValue("Solo controlados (Psicotrópicos)");
            aplicarFiltros();
        } else if ("nueva".equalsIgnoreCase(seccion)) {
            abrirFormularioReceta();
        } else {
            filtroTipo.setValue("Todas las recetas");
            aplicarFiltros();
        }
    }

    private VBox stat(String titulo, Label valor) {
        VBox v = new VBox(2, Ui.label(titulo, "field-label"), valor);
        v.getStyleClass().add("panel");
        v.setPadding(new Insets(12, 18, 12, 18));
        return v;
    }

    private TableColumn<Receta, String> col(String titulo, Function<Receta, String> f) {
        TableColumn<Receta, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }
}
