package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.model.OrdenCompra;
import com.unev.farmjm.model.Proveedor;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.service.CompraService;
import com.unev.farmjm.service.MedicamentoService;
import com.unev.farmjm.util.Async;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;

/** Registro de recepción de compras: cada recepción añade su lote y actualiza existencias en una transacción. */
public class ComprasView extends VBox implements Refrescable {
    private final CompraService servicio = new CompraService();
    private final MedicamentoService medicamentos = new MedicamentoService();
    private final ComboBox<Proveedor> proveedor = new ComboBox<>();
    private final ComboBox<Medicamento> producto = new ComboBox<>();
    private final TextField cantidad = campo("Unidades recibidas");
    private final TextField costo = campo("Costo unitario (RD$)");
    private final TextField codigoLote = campo("Código del lote");
    private final DatePicker vencimiento = new DatePicker();
    private final Button recibir = new Button("Registrar compra y recibir existencias");
    private final Label estado = Ui.label("", "muted");
    private final ObservableList<OrdenCompra> filas = FXCollections.observableArrayList();
    private final TableView<OrdenCompra> tabla = new TableView<>(filas);

    public ComprasView() {
        setSpacing(14);
        proveedor.setPromptText("Proveedor"); producto.setPromptText("Medicamento");
        proveedor.getStyleClass().add("combo-clean"); producto.getStyleClass().add("combo-clean");
        recibir.getStyleClass().add("primary-btn");
        recibir.setOnAction(e -> guardar());
        vencimiento.setValue(LocalDate.now().plusYears(1));

        GridPane form = new GridPane(); form.setHgap(12); form.setVgap(10);
        Button nuevoProveedor = new Button("＋ Proveedor"); nuevoProveedor.getStyleClass().add("secondary-btn");
        nuevoProveedor.setOnAction(e -> crearProveedor());
        HBox proveedores = new HBox(8, proveedor, nuevoProveedor); HBox.setHgrow(proveedor, Priority.ALWAYS);
        campo(form, 0, 0, "PROVEEDOR", proveedores); campo(form, 1, 0, "MEDICAMENTO", producto);
        campo(form, 0, 1, "CANTIDAD", cantidad); campo(form, 1, 1, "COSTO UNITARIO", costo);
        campo(form, 0, 2, "LOTE", codigoLote); campo(form, 1, 2, "VENCIMIENTO", vencimiento);
        VBox panel = new VBox(12, Ui.label("Recepción de compra", "chart-title"),
                Ui.label("La compra, su lote, el inventario y el stock se guardan juntos.", "muted"), form, recibir, estado);
        panel.getStyleClass().add("panel"); panel.setPadding(new Insets(18));
        boolean puedeCrear = Permisos.puede(Estado.usuario, Modulo.COMPRAS, Accion.CREAR);
        panel.setVisible(puedeCrear);
        panel.setManaged(puedeCrear);
        configurarTabla(); VBox.setVgrow(tabla, Priority.ALWAYS);
        getChildren().addAll(Ui.label("Compras y proveedores", "h1"), panel,
                Ui.label("Compras recibidas recientemente", "chart-title"), tabla);
        refrescar();
    }

    private void configurarTabla() {
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getColumns().add(col("Compra", o -> "OC-" + o.getIdOrden()));
        tabla.getColumns().add(col("Fecha", o -> o.getFecha().toString()));
        tabla.getColumns().add(col("Proveedor", o -> o.getProveedor().getNombre()));
        tabla.getColumns().add(col("Estado", OrdenCompra::getEstado));
        tabla.getColumns().add(col("Total", o -> Ui.dinero(o.getTotal())));
        tabla.setPlaceholder(new Label("No hay compras registradas"));
        VBox.setVgrow(tabla, Priority.ALWAYS);
    }

    private void guardar() {
        int unidades; double valor;
        try { unidades = Integer.parseInt(cantidad.getText().trim()); }
        catch (RuntimeException e) { Ui.info("Cantidad inválida", "Escriba un número entero de unidades."); return; }
        try { valor = Double.parseDouble(costo.getText().trim().replace(",", "")); }
        catch (RuntimeException e) { Ui.info("Costo inválido", "Escriba un costo unitario válido."); return; }
        recibir.setDisable(true); estado.setText("Registrando la recepción...");
        Async.run(() -> {
            servicio.recibir(Estado.usuario, proveedor.getValue(), producto.getValue(), unidades, valor,
                    codigoLote.getText(), vencimiento.getValue());
            return medicamentos.listar(Estado.usuario);
        }, lista -> {
            Estado.medicamentos.setAll(lista);
            Integer seleccionado = producto.getValue() == null ? null : producto.getValue().getIdProducto();
            producto.getItems().setAll(lista);
            if (seleccionado != null) lista.stream().filter(m -> m.getIdProducto() == seleccionado).findFirst().ifPresent(producto::setValue);
            cantidad.clear(); costo.clear(); codigoLote.clear();
            estado.setText("Compra recibida y existencias actualizadas."); recibir.setDisable(false); refrescarTabla();
        }, ex -> { estado.setText(Async.mensaje(ex)); estado.getStyleClass().add("error-text"); recibir.setDisable(false); });
    }

    private void crearProveedor() {
        TextField nombre = campo("Nombre del proveedor *"), rnc = campo("RNC"), telefono = campo("Teléfono"), direccion = campo("Dirección");
        Dialog<Proveedor> dialog = new Dialog<>(); dialog.setTitle("Nuevo proveedor"); dialog.setHeaderText("Registre el proveedor para asociarlo a sus compras.");
        ButtonType guardar = new ButtonType("Guardar proveedor", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(guardar, ButtonType.CANCEL);
        GridPane g = new GridPane(); g.setHgap(10); g.setVgap(8);
        campo(g,0,0,"NOMBRE",nombre); campo(g,1,0,"RNC",rnc); campo(g,0,1,"TELÉFONO",telefono); campo(g,1,1,"DIRECCIÓN",direccion);
        dialog.getDialogPane().setContent(g); dialog.getDialogPane().getStylesheets().add(Ui.css());
        ThemeManager.aplicar(dialog.getDialogPane());
        dialog.setResultConverter(b -> b == guardar ? new Proveedor(0,nombre.getText().trim(),rnc.getText().trim(),telefono.getText().trim(),direccion.getText().trim()) : null);
        dialog.showAndWait().ifPresent(p -> {
            if (p.getNombre().isBlank()) { Ui.info("Dato requerido", "Escriba el nombre del proveedor."); return; }
            Async.run(() -> servicio.crearProveedor(Estado.usuario,p), creado -> {
                proveedor.getItems().add(creado); proveedor.setValue(creado); estado.setText("Proveedor registrado.");
            }, ex -> Ui.error(Async.mensaje(ex)));
        });
    }

    private void refrescarTabla() {
        Async.run(() -> servicio.recientes(Estado.usuario), filas::setAll, ex -> estado.setText(Async.mensaje(ex)));
    }

    @Override public void refrescar() {
        Async.run(() -> servicio.proveedores(Estado.usuario), proveedor.getItems()::setAll,
                ex -> estado.setText(Async.mensaje(ex)));
        producto.getItems().setAll(Estado.medicamentos);
        refrescarTabla();
    }

    private static TextField campo(String prompt) { TextField t = new TextField(); t.setPromptText(prompt); t.getStyleClass().add("input"); return t; }
    private static void campo(GridPane g, int x, int y, String titulo, javafx.scene.Node control) {
        VBox box = new VBox(4, Ui.label(titulo, "field-label"), control); GridPane.setHgrow(box, Priority.ALWAYS); g.add(box, x, y);
    }
    private TableColumn<OrdenCompra,String> col(String titulo, java.util.function.Function<OrdenCompra,String> f) {
        TableColumn<OrdenCompra,String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(x -> new SimpleStringProperty(f.apply(x.getValue()))); return c;
    }
}
