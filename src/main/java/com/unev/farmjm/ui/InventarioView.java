package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.model.Lote;
import com.unev.farmjm.model.Medicamento;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.service.MedicamentoService;
import com.unev.farmjm.service.AjusteInventarioService;
import com.unev.farmjm.util.Async;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Locale;

import java.util.List;
import java.util.function.Function;

/** Inventario & Lotes: tabla enlazada a las propiedades observables de Medicamento, con CRUD en modales. */
public class InventarioView extends VBox implements Refrescable {

    private final MedicamentoService servicio = new MedicamentoService();
    private final AjusteInventarioService ajustes = new AjusteInventarioService();
    private final FilteredList<Medicamento> filtrados = new FilteredList<>(Estado.medicamentos, m -> true);
    private final TableView<Medicamento> tabla = new TableView<>();
    private final TextField filtroMedicamento = new TextField();
    private final TextField filtroActivo = new TextField();
    private final TextField filtroLote = new TextField();
    private final ComboBox<String> filtroCategoria = new ComboBox<>();
    private final DatePicker filtroDesde = new DatePicker();
    private final DatePicker filtroHasta = new DatePicker();
    private final Label statProductos = Ui.label("0", "stat");
    private final Label statStock = Ui.label("0", "stat");
    private final Label statAlertas = Ui.label("0", "stat");
    private final Label lblError = Ui.label("", "error-text");

    public InventarioView() {
        setSpacing(14);
        SortedList<Medicamento> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
        Rejilla stats = new Rejilla(3, 3, 1);
        stats.setNodos(List.of(stat("Medicamentos", statProductos), stat("Unidades en stock", statStock),
                stat("Lotes vencidos o por vencer (≤ 90 días)", statAlertas)));

        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getColumns().add(col("Código", m -> m.getCodigo()));
        tabla.getColumns().add(col("Medicamento", m -> m.getNombre()));

        TableColumn<Medicamento, String> activo = new TableColumn<>("Principio activo");
        activo.setCellValueFactory(c -> c.getValue().principioActivoProperty());   // propiedad observable
        tabla.getColumns().add(activo);
        TableColumn<Medicamento, String> pres = new TableColumn<>("Presentación");
        pres.setCellValueFactory(c -> c.getValue().presentacionProperty());       // propiedad observable
        tabla.getColumns().add(pres);

        tabla.getColumns().add(col("Categoría", m -> m.getCategoria().getNombre()));
        tabla.getColumns().add(col("Precio", m -> Ui.dinero(m.getPrecio())));
        tabla.getColumns().add(col("Stock", m -> String.valueOf(m.getStock())));
        tabla.getColumns().add(col("Lote", m -> m.getLoteProximo() == null ? "-" : m.getLoteProximo().getCodigoLote()));
        tabla.getColumns().add(col("Vence", m -> m.getLoteProximo() == null ? "-" : m.getLoteProximo().getFechaVencimiento().toString()));
        tabla.getColumns().add(col("Estado", m -> estado(m)));
        Responsive.columnasPrincipales(tabla,
                new String[]{"Código", "Medicamento", "Precio", "Stock", "Vence", "Estado"},
                new String[]{"Medicamento", "Precio", "Stock", "Estado"});
        VBox.setVgrow(tabla, Priority.ALWAYS);

        Button nuevo = Ui.boton("＋ Nuevo medicamento", "primary-btn", () -> abrir(null));
        Button ajustar = Ui.boton("± Ajustar inventario", "secondary-btn", this::abrirAjuste);
        Button editar = Ui.boton("Editar", "secondary-btn", () -> abrir(tabla.getSelectionModel().getSelectedItem()));
        Button eliminar = Ui.boton("Eliminar", "danger-btn", this::eliminar);
        editar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        eliminar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        ocultarSiNoPuede(nuevo, Accion.CREAR);
        ocultarSiNoPuede(ajustar, Accion.EDITAR);
        ocultarSiNoPuede(editar, Accion.EDITAR);
        ocultarSiNoPuede(eliminar, Accion.ELIMINAR);
        FlowPane barra = new FlowPane(10, 10, nuevo, ajustar, editar, eliminar);
        barra.getStyleClass().add("toolbar");

        filtroMedicamento.setPromptText("Nombre del medicamento");
        filtroActivo.setPromptText("Principio activo");
        filtroLote.setPromptText("Código del lote");
        filtroCategoria.setPromptText("Todas las categorías");
        filtroCategoria.setMaxWidth(Double.MAX_VALUE);
        FlowPane filtros = new FlowPane(10, 8,
                filtro("MEDICAMENTO", filtroMedicamento), filtro("PRINCIPIO ACTIVO", filtroActivo),
                filtro("CATEGORÍA", filtroCategoria), filtro("LOTE", filtroLote),
                filtro("VENCE DESDE", filtroDesde), filtro("VENCE HASTA", filtroHasta));
        filtros.getStyleClass().add("panel");
        filtroMedicamento.textProperty().addListener((o, a, b) -> aplicarFiltros());
        filtroActivo.textProperty().addListener((o, a, b) -> aplicarFiltros());
        filtroLote.textProperty().addListener((o, a, b) -> aplicarFiltros());
        filtroCategoria.valueProperty().addListener((o, a, b) -> aplicarFiltros());
        filtroDesde.valueProperty().addListener((o, a, b) -> aplicarFiltros());
        filtroHasta.valueProperty().addListener((o, a, b) -> aplicarFiltros());

        getChildren().addAll(Ui.label("Inventario & Lotes", "h1"),
                Ui.label("Existencias por medicamento y lote más próximo a vencer (regla FEFO).", "muted"),
                stats, filtros, barra, lblError, tabla);
        refrescar();
    }

    private void ocultarSiNoPuede(Button b, Accion a) {
        boolean ok = Permisos.puede(Estado.usuario, Modulo.INVENTARIO, a);
        b.setVisible(ok);
        b.setManaged(ok);
    }

    private void abrir(Medicamento m) {
        Async.run(servicio::categorias,
                cats -> new MedicamentoDialog(getScene().getWindow(), servicio, cats, m, this::recargar).mostrar(),
                ex -> Ui.error(Async.mensaje(ex)));
    }

    private void abrirAjuste() {
        Medicamento medicamento = tabla.getSelectionModel().getSelectedItem();
        if (medicamento == null) {
            Ui.info("Seleccione un medicamento", "Seleccione una fila de la tabla para registrar el ajuste.");
            return;
        }
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Ajuste de inventario");
        dialog.setHeaderText("Actualizar existencias de " + medicamento.getNombre());
        ButtonType aplicar = new ButtonType("Aplicar ajuste", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(aplicar, ButtonType.CANCEL);
        ComboBox<String> tipo = new ComboBox<>();
        tipo.getItems().setAll("Salida (merma o vencimiento)", "Entrada (regularización)");
        tipo.getSelectionModel().selectFirst();
        TextField cantidad = new TextField(); cantidad.setPromptText("Unidades");
        TextField motivo = new TextField(); motivo.setPromptText("Motivo del ajuste");
        TextField lote = new TextField(); lote.setPromptText("Código del nuevo lote");
        DatePicker vencimiento = new DatePicker(LocalDate.now().plusYears(1));
        Label error = Ui.label("", "error-text");
        VBox camposLote = new VBox(8,
                new VBox(4, Ui.label("CÓDIGO DEL NUEVO LOTE", "field-label"), lote),
                new VBox(4, Ui.label("VENCIMIENTO", "field-label"), vencimiento));
        Runnable actualizarLote = () -> {
            boolean entrada = tipo.getValue() != null && tipo.getValue().startsWith("Entrada");
            camposLote.setVisible(entrada); camposLote.setManaged(entrada);
        };
        tipo.valueProperty().addListener((o, a, b) -> actualizarLote.run());
        actualizarLote.run();
        dialog.getDialogPane().setContent(new VBox(10,
                new VBox(4, Ui.label("TIPO DE AJUSTE", "field-label"), tipo),
                new VBox(4, Ui.label("CANTIDAD", "field-label"), cantidad),
                new VBox(4, Ui.label("MOTIVO", "field-label"), motivo), camposLote, error));
        javafx.scene.Node botonAplicar = dialog.getDialogPane().lookupButton(aplicar);
        botonAplicar.addEventFilter(javafx.event.ActionEvent.ACTION, evento -> {
            evento.consume();
            int unidades;
            try { unidades = Integer.parseInt(cantidad.getText().trim()); }
            catch (RuntimeException ex) { error.setText("Escriba una cantidad entera mayor que cero."); return; }
            if (unidades <= 0) { error.setText("La cantidad debe ser mayor que cero."); return; }
            boolean entrada = tipo.getValue().startsWith("Entrada");
            int cambio = entrada ? unidades : -unidades;
            botonAplicar.setDisable(true);
            Async.run(() -> { ajustes.registrar(Estado.usuario, medicamento, cambio, motivo.getText(), lote.getText(), vencimiento.getValue()); return Boolean.TRUE; },
                    ok -> { dialog.close(); recargar(); },
                    ex -> { error.setText(Async.mensaje(ex)); botonAplicar.setDisable(false); });
        });
        dialog.showAndWait();
    }

    private void eliminar() {
        Medicamento m = tabla.getSelectionModel().getSelectedItem();
        if (m == null) return;
        if (!Ui.confirmar("Eliminar medicamento", "¿Eliminar " + m.getNombre() + " del inventario? "
                + "Sus ventas anteriores se conservan.")) return;
        Async.run(() -> { servicio.eliminar(Estado.usuario, m); return Boolean.TRUE; },
                ok -> recargar(), ex -> Ui.error(Async.mensaje(ex)));
    }

    /** Vuelve a leer los medicamentos de MySQL y actualiza la tabla sin reiniciar la aplicación. */
    private void recargar() {
        lblError.setText("");
        Async.run(() -> servicio.listar(Estado.usuario),
                lista -> { Estado.medicamentos.setAll(lista); refrescar(); },
                ex -> lblError.setText(Async.mensaje(ex)));
    }

    private String estado(Medicamento m) {
        Lote l = m.getLoteProximo();
        if (l != null && l.estaVencido()) return "Vencido";
        if (l != null && l.getDiasParaVencer() <= 30) return "Vence en " + l.getDiasParaVencer() + " días";
        if (l != null && l.getDiasParaVencer() <= 90) return "Por vencer";
        if (m.getStock() <= 10) return "Stock bajo";
        return "Vigente";
    }

    private TableColumn<Medicamento, String> col(String titulo, Function<Medicamento, String> f) {
        TableColumn<Medicamento, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }

    private VBox stat(String titulo, Label valor) {
        VBox v = new VBox(2, Ui.label(titulo, "field-label"), valor);
        v.getStyleClass().add("panel");
        v.setPadding(new Insets(12, 18, 12, 18));
        return v;
    }

    private VBox filtro(String titulo, javafx.scene.Node control) {
        VBox caja = new VBox(4, Ui.label(titulo, "field-label"), control);
        caja.setMinWidth(150);
        caja.setPrefWidth(190);
        return caja;
    }

    private void aplicarFiltros() {
        String medicamento = normalizar(filtroMedicamento.getText());
        String activo = normalizar(filtroActivo.getText());
        String lote = normalizar(filtroLote.getText());
        String categoria = filtroCategoria.getValue();
        LocalDate desde = filtroDesde.getValue();
        LocalDate hasta = filtroHasta.getValue();
        filtrados.setPredicate(m -> {
            Lote l = m.getLoteProximo();
            String nombreCategoria = m.getCategoria() == null ? "" : m.getCategoria().getNombre();
            String codigoLote = l == null ? "" : l.getCodigoLote();
            LocalDate vencimiento = l == null ? null : l.getFechaVencimiento();
            return normalizar(m.getNombre()).contains(medicamento)
                    && normalizar(m.getPrincipioActivo()).contains(activo)
                    && normalizar(codigoLote).contains(lote)
                    && (categoria == null || "Todas".equals(categoria) || categoria.equals(nombreCategoria))
                    && (desde == null || (vencimiento != null && !vencimiento.isBefore(desde)))
                    && (hasta == null || (vencimiento != null && !vencimiento.isAfter(hasta)));
        });
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public void refrescar() {
        String categoriaActual = filtroCategoria.getValue();
        java.util.List<String> categorias = Estado.medicamentos.stream()
                .map(m -> m.getCategoria() == null ? "" : m.getCategoria().getNombre())
                .filter(s -> !s.isBlank()).distinct().sorted(Comparator.naturalOrder()).toList();
        filtroCategoria.getItems().setAll("Todas");
        filtroCategoria.getItems().addAll(categorias);
        filtroCategoria.setValue(categoriaActual != null && categorias.contains(categoriaActual) ? categoriaActual : "Todas");
        statProductos.setText(String.valueOf(Estado.medicamentos.size()));
        statStock.setText(String.valueOf(Estado.medicamentos.stream().mapToInt(Medicamento::getStock).sum()));
        statAlertas.setText(String.valueOf(Estado.alertas().size()));
        tabla.refresh();
        aplicarFiltros();
    }

    /** Desplaza el foco o aplica filtros según la opción del submenú o menú superior. */
    public void irASeccion(String seccion) {
        if ("alertas".equalsIgnoreCase(seccion)) {
            filtroMedicamento.clear();
            filtroActivo.clear();
            filtroLote.clear();
            filtroCategoria.setValue("Todas");
            filtroDesde.setValue(null);
            filtroHasta.setValue(LocalDate.now().plusDays(90));
            aplicarFiltros();
            tabla.requestFocus();
        } else if ("ajustes".equalsIgnoreCase(seccion)) {
            abrirAjuste();
        } else if ("lotes".equalsIgnoreCase(seccion)) {
            filtroMedicamento.clear();
            filtroActivo.clear();
            filtroLote.clear();
            filtroCategoria.setValue("Todas");
            filtroDesde.setValue(null);
            filtroHasta.setValue(null);
            aplicarFiltros();
            filtroLote.requestFocus();
        } else if ("medicamentos".equalsIgnoreCase(seccion)) {
            filtroMedicamento.clear();
            filtroActivo.clear();
            filtroLote.clear();
            filtroCategoria.setValue("Todas");
            filtroDesde.setValue(null);
            filtroHasta.setValue(null);
            aplicarFiltros();
            filtroMedicamento.requestFocus();
        }
    }
}
