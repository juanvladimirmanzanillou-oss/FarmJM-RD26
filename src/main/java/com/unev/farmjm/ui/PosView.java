package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.model.*;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.service.FacturaService;
import com.unev.farmjm.service.MedicamentoService;
import com.unev.farmjm.util.Async;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.LinkedHashMap;
import java.util.Map;


/** Punto de Venta (POS): catálogo de medicamentos + orden de venta. */
public class PosView extends StackPane implements Refrescable {

    private final FacturaService servicio = new FacturaService();
    private final VBox catalogo;
    private final VBox orden;
    private ScrollPane scrollCarrito;
    private Button btnProcesar;
    private int columnas = 3;

    private final GridPane grid = new GridPane();
    private final TextField txtBuscar = new TextField();
    private final ComboBox<String> cmbCategoria = new ComboBox<>();
    private final VBox listaCarrito = new VBox();
    private final ComboBox<ComprobanteFiscal> cmbNcf = new ComboBox<>();
    private final ComboBox<Descuento> cmbDescuento = new ComboBox<>();
    private final Label lblSubtotal = Ui.label("RD$ 0.00", "tot-value");
    private final Label lblDescuento = Ui.label("- RD$ 0.00", "tot-discount");
    private final Label lblSeguro = Ui.label("- RD$ 0.00", "tot-discount");
    private final Label lblItbis = Ui.label("RD$ 0.00", "tot-value");
    private final Label lblTotal = Ui.label("RD$ 0.00", "tot-big-value");
    private final CheckBox chkArs = new CheckBox("🏥 Cobertura de Seguro Médico (ARS)");
    private final ComboBox<String> cmbArs = new ComboBox<>();
    private final TextField txtAfiliado = new TextField();
    private final TextField txtAutorizacion = new TextField();
    private final Label lblAvisoControlado = Ui.label("", "error-text");
    private final Button btnEfectivo = new Button("Efectivo");
    private final Button btnTarjeta = new Button("Tarjeta");
    private final Button btnMixto = new Button("Mixto");
    private String metodoPago = "Efectivo";
    private Factura factura = new Factura();   // la orden de venta actual es un objeto Factura

    public PosView() {
        catalogo = construirCatalogo();
        orden = construirOrden();
        Responsive.alCambiar(this::aplicarModo);   // 3 columnas en escritorio, 2 en tableta/teléfono; carrito debajo en teléfono
        refrescar();
    }

    // ------------------------------------------------------------ catálogo
    private VBox construirCatalogo() {
        txtBuscar.setPromptText("Buscar medicamento por nombre, código o principio activo...");
        txtBuscar.getStyleClass().add("search");
        HBox.setHgrow(txtBuscar, Priority.ALWAYS);
        txtBuscar.textProperty().addListener((o, a, b) -> construirGrid());

        cmbCategoria.getStyleClass().add("combo-clean");
        cmbCategoria.setPrefWidth(210);
        cmbCategoria.setOnAction(e -> construirGrid());

        grid.setHgap(14);
        grid.setVgap(14);
        grid.setPadding(new Insets(2, 8, 8, 2));

        ScrollPane sp = new ScrollPane(grid);
        sp.setFitToWidth(true);
        VBox.setVgrow(sp, Priority.ALWAYS);

        Button btnBio = Ui.boton("🔄 Ver genéricos / bioequivalentes", "secondary-btn", () -> abrirBioequivalentes(null));
        btnBio.setTooltip(new Tooltip("Consultar alternativas bioequivalentes con el mismo principio activo"));

        VBox panel = new VBox(14, new HBox(12, txtBuscar, cmbCategoria, btnBio), sp);
        panel.getStyleClass().add("panel");
        panel.setPadding(new Insets(16));
        HBox.setHgrow(panel, Priority.ALWAYS);
        return panel;
    }

    private void construirGrid() {
        grid.getChildren().clear();
        String q = txtBuscar.getText() == null ? "" : txtBuscar.getText().toLowerCase().trim();
        String cat = cmbCategoria.getValue();
        int i = 0;
        for (Medicamento m : Estado.medicamentos) {
            boolean texto = q.isEmpty() || m.getNombre().toLowerCase().contains(q)
                    || m.getCodigo().toLowerCase().contains(q)
                    || m.getPrincipioActivo().toLowerCase().contains(q);
            boolean categoria = cat == null || cat.startsWith("Todas") || m.getCategoria().getNombre().equals(cat);
            if (texto && categoria) {
                grid.add(tarjeta(m), i % columnas, i / columnas);
                i++;
            }
        }
    }

    private VBox tarjeta(Medicamento m) {
        boolean disponible = m.getStock() > 0 && m.getLoteVigenteFefo() != null;
        Label receta = Ui.label("RECETA", "badge", "badge-receta");
        receta.setVisible(m.isRequiereReceta());
        receta.setManaged(m.isRequiereReceta());
        Label controlado = Ui.label("CONTROLADO", "badge", "badge-bad");
        controlado.setVisible(m.isControlado());
        controlado.setManaged(m.isControlado());
        HBox arriba = new HBox(6, Ui.label(m.getCodigo(), "card-code"), Ui.espacio(), receta, controlado);
        arriba.setAlignment(Pos.CENTER_LEFT);

        Separator sep = new Separator();
        sep.setPadding(new Insets(4, 0, 2, 0));
        HBox pie = new HBox(Ui.label(Ui.dinero(m.getPrecio()), "card-price"), Ui.espacio(), Ui.badgeLote(m.getLoteProximo()));
        pie.setAlignment(Pos.CENTER_LEFT);

        Button btnAlt = new Button("🔄 Alternativas");
        btnAlt.getStyleClass().add("link-btn");
        btnAlt.setOnAction(e -> { e.consume(); abrirBioequivalentes(m); });

        HBox filaPie = new HBox(Ui.label(disponible ? "Stock: " + m.getStock() : "No disponible para venta", "card-stock"), Ui.espacio(), btnAlt);
        filaPie.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(3, arriba, Ui.label(m.getNombre(), "card-name"), Ui.label(m.getPrincipioActivo(), "card-sub"),
                sep, pie, filaPie);
        card.getStyleClass().add("card");
        card.setMaxWidth(Double.MAX_VALUE);
        if (disponible) card.setOnMouseClicked(e -> agregar(m));
        else card.setOpacity(0.58);
        return card;
    }

    // ------------------------------------------------------------ orden de venta
    private VBox construirOrden() {
        Button limpiar = new Button("Limpiar");
        limpiar.getStyleClass().add("cart-clear");
        limpiar.setOnAction(e -> nuevaFactura());
        HBox titulo = new HBox(8, Ui.label("🛍", "cart-title"), Ui.label("Orden de Venta", "cart-title"), Ui.espacio(), limpiar);
        titulo.setAlignment(Pos.CENTER_LEFT);

        cmbNcf.getItems().setAll(Estado.comprobantes);
        cmbNcf.getSelectionModel().select(1);   // B02 - Consumidor Final
        cmbNcf.getStyleClass().add("ncf-combo");
        cmbNcf.setMaxWidth(Double.MAX_VALUE);

        VBox header = new VBox(10, titulo, Ui.label("TIPO COMPROBANTE FISCAL (NCF)", "cart-label"), cmbNcf);
        header.getStyleClass().add("cart-header");
        header.setPadding(new Insets(16));

        listaCarrito.setPadding(new Insets(4, 12, 4, 12));
        scrollCarrito = new ScrollPane(listaCarrito);
        scrollCarrito.setFitToWidth(true);
        VBox.setVgrow(scrollCarrito, Priority.ALWAYS);

        cmbDescuento.getItems().setAll(Estado.descuentos);
        cmbDescuento.getSelectionModel().selectFirst();
        cmbDescuento.setOnAction(e -> refrescarCarrito());
        cmbDescuento.setMaxWidth(150);

        // Configuración de Seguro Médico / ARS (Farmacias de cadena y grandes sucursales)
        chkArs.getStyleClass().add("field-label");
        cmbArs.getItems().setAll(
                "Senasa Contributivo (80%)",
                "Senasa Subsidiado (90%)",
                "Primera ARS de Humano (80%)",
                "Mapfre Salud ARS (80%)",
                "ARS Universal (80%)",
                "ARS Monumental (75%)"
        );
        cmbArs.getSelectionModel().selectFirst();
        cmbArs.getStyleClass().add("combo-clean");
        cmbArs.setMaxWidth(Double.MAX_VALUE);
        txtAfiliado.setPromptText("No. de Afiliado / NSS");
        txtAfiliado.getStyleClass().add("input");
        txtAutorizacion.setPromptText("No. de Autorización");
        txtAutorizacion.getStyleClass().add("input");

        VBox boxCamposArs = new VBox(6,
                new VBox(4, Ui.label("ASEGURADORA (ARS)", "field-label"), cmbArs),
                new HBox(8, new VBox(4, Ui.label("AFILIADO / CARNET", "field-label"), txtAfiliado),
                            new VBox(4, Ui.label("AUTORIZACIÓN", "field-label"), txtAutorizacion)));
        boxCamposArs.setVisible(false);
        boxCamposArs.setManaged(false);

        chkArs.selectedProperty().addListener((o, a, activo) -> {
            boxCamposArs.setVisible(activo);
            boxCamposArs.setManaged(activo);
            refrescarCarrito();
        });
        cmbArs.setOnAction(e -> refrescarCarrito());
        txtAfiliado.textProperty().addListener((o, a, b) -> refrescarCarrito());
        txtAutorizacion.textProperty().addListener((o, a, b) -> refrescarCarrito());

        VBox seccionArs = new VBox(6, chkArs, boxCamposArs);
        seccionArs.getStyleClass().add("panel");
        seccionArs.setPadding(new Insets(10, 14, 10, 14));

        HBox fSub = new HBox(Ui.label("Subtotal:", "tot-label"), Ui.espacio(), lblSubtotal);
        HBox fDesc = new HBox(8, Ui.label("Descuento:", "tot-label"), cmbDescuento, Ui.espacio(), lblDescuento);
        fDesc.setAlignment(Pos.CENTER_LEFT);
        HBox fSeguro = new HBox(Ui.label("Cobertura ARS:", "tot-label"), Ui.espacio(), lblSeguro);
        HBox fItbis = new HBox(Ui.label("ITBIS (18%):", "tot-label"), Ui.espacio(), lblItbis);
        HBox fTotal = new HBox(Ui.label("COPAGO / TOTAL:", "tot-big"), Ui.espacio(), lblTotal);
        fTotal.setAlignment(Pos.CENTER_LEFT);
        lblAvisoControlado.setWrapText(true);
        VBox totales = new VBox(8, fSub, fDesc, fSeguro, fItbis, new Separator(), fTotal, lblAvisoControlado);
        totales.getStyleClass().add("totals");
        totales.setPadding(new Insets(14, 16, 10, 16));

        for (Button b : new Button[]{btnEfectivo, btnTarjeta, btnMixto}) {
            b.getStyleClass().add("pay-btn");
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setOnAction(e -> { metodoPago = b.getText(); marcarPago(); });
        }
        marcarPago();
        HBox pagos = new HBox(8, btnEfectivo, btnTarjeta, btnMixto);

        btnProcesar = new Button("🖨  PROCESAR FACTURA [F2]");
        btnProcesar.getStyleClass().add("process-btn");
        btnProcesar.setMaxWidth(Double.MAX_VALUE);
        btnProcesar.setOnAction(e -> procesar());
        boolean puedeFacturar = Permisos.puede(Estado.usuario, Modulo.POS, Accion.CREAR);
        btnProcesar.setVisible(puedeFacturar);
        btnProcesar.setManaged(puedeFacturar);

        VBox pie = new VBox(10, pagos, btnProcesar);
        pie.setPadding(new Insets(0, 16, 16, 16));
        pie.getStyleClass().add("totals-pie");

        VBox panel = new VBox(header, scrollCarrito, seccionArs, totales, pie);
        panel.getStyleClass().add("panel");
        return panel;
    }

    private void marcarPago() {
        for (Button b : new Button[]{btnEfectivo, btnTarjeta, btnMixto}) {
            b.getStyleClass().remove("pay-active");
            if (b.getText().equals(metodoPago)) b.getStyleClass().add("pay-active");
        }
    }

    private int cantidadEnCarrito(Medicamento m) {
        for (DetalleFactura d : factura.getDetalles()) if (d.getProducto() == m) return d.getCantidad();
        return 0;
    }

    private void agregar(Medicamento m) {
        if (!Estado.cajaAbierta.get()) {
            Ui.info("Caja cerrada", "Debe abrir la caja antes de facturar.");
            return;
        }
        int enCarrito = cantidadEnCarrito(m);
        if (enCarrito >= m.getStock()) {
            Ui.info("Stock insuficiente", "No hay más unidades disponibles de " + m.getNombre() + ".");
            return;
        }
        if (m.getLoteVigenteFefo() == null) {
            Ui.info("Sin lote vigente", "No se puede vender " + m.getNombre()
                    + " porque no tiene existencias en lotes vigentes. Revise el inventario.");
            return;
        }
        if (m.isRequiereReceta() && enCarrito == 0) {
            String tipo = m.isControlado() ? "medicamento CONTROLADO" : "medicamento con receta";
            if (!Ui.confirmar("Receta requerida", m.getNombre() + " es un " + tipo + ".\n¿Se verificó la receta del paciente?")) return;
            Estado.log("Recetas", "Receta verificada para " + m.getNombre());
        }
        for (DetalleFactura d : factura.getDetalles()) {
            if (d.getProducto() == m) {
                d.cambiarCantidad(d.getCantidad() + 1);
                refrescarCarrito();
                return;
            }
        }
        factura.agregarDetalle(new DetalleFactura(factura.getDetalles().size() + 1, m, m.getLoteVigenteFefo(), 1, m.getPrecio(), m.getPrecio()));
        refrescarCarrito();
    }

    private void refrescarCarrito() {
        listaCarrito.getChildren().clear();
        if (factura.getDetalles().isEmpty()) {
            VBox vacio = new VBox(8, Ui.label("🛒", "cart-empty-icon"), Ui.label("Carrito vacío. Selecciona productos", "cart-empty"));
            vacio.setAlignment(Pos.CENTER);
            vacio.setPadding(new Insets(40, 0, 40, 0));
            listaCarrito.getChildren().add(vacio);
        }
        for (DetalleFactura d : new java.util.ArrayList<>(factura.getDetalles())) {
            Label nombre = Ui.label(d.getProducto().getNombre(), "cart-item-name");
            nombre.setMinWidth(0);
            VBox info = new VBox(2, nombre, Ui.label(Ui.dinero(d.getPrecioUnitario()) + " c/u", "cart-item-sub"));
            HBox.setHgrow(info, Priority.ALWAYS);

            Button menos = new Button("−");
            Button mas = new Button("+");
            menos.getStyleClass().add("qty-btn");
            mas.getStyleClass().add("qty-btn");
            menos.setOnAction(e -> {
                if (d.getCantidad() > 1) d.cambiarCantidad(d.getCantidad() - 1); else factura.getDetalles().remove(d);
                refrescarCarrito();
            });
            mas.setOnAction(e -> {
                if (d.getCantidad() < d.getProducto().getStock()) d.cambiarCantidad(d.getCantidad() + 1);
                refrescarCarrito();
            });
            Label cant = new Label(String.valueOf(d.getCantidad()));
            cant.setMinWidth(22);
            cant.setAlignment(Pos.CENTER);
            Label sub = Ui.label(Ui.dinero(d.getSubtotal()), "cart-item-name");
            sub.setMinWidth(78);
            sub.setAlignment(Pos.CENTER_RIGHT);
            Button quitar = new Button("✕");
            quitar.getStyleClass().add("remove-btn");
            quitar.setOnAction(e -> { factura.getDetalles().remove(d); refrescarCarrito(); });

            HBox fila = new HBox(6, info, menos, cant, mas, sub, quitar);
            fila.setAlignment(Pos.CENTER_LEFT);
            fila.getStyleClass().add("cart-row");
            listaCarrito.getChildren().add(fila);
        }

        factura.setDescuento(cmbDescuento.getValue());
        double sub = 0;
        for (DetalleFactura d : factura.getDetalles()) sub += d.getSubtotal();
        double pctDesc = (cmbDescuento.getValue() != null) ? Math.max(0, Math.min(100, cmbDescuento.getValue().getPorcentaje())) : 0;
        double montoDesc = sub * pctDesc / 100.0;
        double baseAntesArs = Math.max(0, sub - montoDesc);

        if (chkArs.isSelected()) {
            String arsSel = cmbArs.getValue();
            double pctArs = 0.80; // 80% estándar en farmacias dominicanas
            if (arsSel != null && arsSel.contains("90%")) pctArs = 0.90;
            else if (arsSel != null && arsSel.contains("75%")) pctArs = 0.75;
            double montoArs = Math.round(baseAntesArs * pctArs * 100.0) / 100.0;
            factura.setArs(arsSel != null ? arsSel.split(" \\(")[0] : "ARS");
            factura.setNoAfiliado(txtAfiliado.getText().trim());
            factura.setNoAutorizacion(txtAutorizacion.getText().trim());
            factura.setCoberturaSeguro(montoArs);
        } else {
            factura.setArs(null);
            factura.setNoAfiliado(null);
            factura.setNoAutorizacion(null);
            factura.setCoberturaSeguro(0);
        }

        factura.calcularTotales();
        lblSubtotal.setText(Ui.dinero(factura.getSubtotal()));
        lblDescuento.setText("- " + Ui.dinero(factura.getDescuentoAplicado()));
        lblSeguro.setText("- " + Ui.dinero(factura.getCoberturaSeguro()));
        lblItbis.setText(Ui.dinero(factura.getItbis()));
        lblTotal.setText(Ui.dinero(factura.getCopago()));

        boolean tieneControlado = factura.getDetalles().stream().anyMatch(d -> {
            Producto p = d.getProducto();
            return p instanceof Medicamento m && (m.isControlado() || m.isRequiereReceta());
        });
        lblAvisoControlado.setVisible(tieneControlado);
        lblAvisoControlado.setManaged(tieneControlado);
        lblAvisoControlado.setText(tieneControlado ? "⚠️ Contiene medicamentos con receta / controlados (DNCD). Retenga la receta física." : "");
    }

    private void nuevaFactura() {
        factura = new Factura();
        cmbDescuento.getSelectionModel().selectFirst();
        chkArs.setSelected(false);
        txtAfiliado.clear();
        txtAutorizacion.clear();
        refrescarCarrito();
        construirGrid();
    }

    /** Procesa la factura: asigna NCF, descuenta stock, registra el pago y deja constancia en el log (todo en MySQL). */
    public void procesar() {
        if (!Permisos.puede(Estado.usuario, Modulo.POS, Accion.CREAR)) return;
        if (!Estado.cajaAbierta.get()) {
            Ui.info("Caja cerrada", "Debe abrir la caja antes de facturar.");
            return;
        }
        if (factura.getDetalles().isEmpty()) {
            Ui.info("Carrito vacío", "Seleccione al menos un medicamento.");
            return;
        }
        if (chkArs.isSelected() && (txtAfiliado.getText().isBlank() || txtAutorizacion.getText().isBlank())) {
            Ui.info("Datos de Seguro Incompletos", "Para facturar con ARS debe ingresar el Carnet/Afiliado y la Autorización electrónica.");
            return;
        }

        final Factura aProcesar = factura;
        final ComprobanteFiscal tipo = cmbNcf.getValue();
        final String metodo = metodoPago;
        aProcesar.setDescuento(cmbDescuento.getValue());
        aProcesar.calcularTotales();
        Map<String, Double> pagos = new LinkedHashMap<>();
        if ("Mixto".equals(metodo)) {
            javafx.scene.control.TextInputDialog dialog = new javafx.scene.control.TextInputDialog(String.format(java.util.Locale.US, "%.2f", aProcesar.getTotal() / 2));
            dialog.setTitle("Pago mixto");
            dialog.setHeaderText("Distribuir pago entre efectivo y tarjeta");
            dialog.setContentText("Monto en efectivo (el resto se cobrará a tarjeta), total " + Ui.dinero(aProcesar.getTotal()) + ":");
            java.util.Optional<String> entrada = dialog.showAndWait();
            if (entrada.isEmpty()) return;
            try {
                double efectivo = Double.parseDouble(entrada.get().trim().replace(",", ""));
                if (!Double.isFinite(efectivo) || efectivo <= 0 || efectivo >= aProcesar.getTotal()) throw new NumberFormatException();
                pagos.put("Efectivo", efectivo);
                pagos.put("Tarjeta", Math.round((aProcesar.getTotal() - efectivo) * 100.0) / 100.0);
            } catch (NumberFormatException ex) {
                Ui.info("Monto inválido", "Para un pago mixto, el efectivo debe ser mayor que cero y menor al total.");
                return;
            }
        } else pagos.put(metodo, aProcesar.getTotal());
        btnProcesar.setDisable(true);
        Async.run(() -> servicio.procesar(Estado.usuario, aProcesar, tipo, pagos, Estado.caja),
                f -> {
                    for (DetalleFactura d : f.getDetalles()) {
                        Producto p = d.getProducto();
                        p.setStock(p.getStock() - d.getCantidad());
                    }
                    Estado.ventasEfectivo += pagos.getOrDefault("Efectivo", 0.0);
                    btnProcesar.setDisable(false);
                    Ui.info("Factura procesada",
                            "Factura: " + f.getNumero() + "\nNCF: " + f.getComprobante().getSecuencia()
                                    + (f.getArs() != null ? "\nARS: " + f.getArs() + " | Aut: " + f.getNoAutorizacion() + "\nCobertura ARS: " + Ui.dinero(f.getCoberturaSeguro()) + "\nCopago paciente: " + Ui.dinero(f.getCopago()) : "")
                                    + "\nMétodo de pago: " + String.join(" + ", pagos.keySet()) + "\nTotal pagado: " + Ui.dinero(f.getTotal()));
                    nuevaFactura();
                    Async.run(() -> new MedicamentoService().listar(Estado.usuario), lista -> {
                        Estado.medicamentos.setAll(lista);
                        construirGrid();
                    }, ex -> { /* La venta quedó registrada; el siguiente refresco volverá a cargar existencias. */ });
                },
                ex -> {
                    btnProcesar.setDisable(false);
                    Ui.error(Async.mensaje(ex));
                });
    }

    /** Diálogo de Bioequivalentes y Genéricos: consulta alternativas por principio activo (función de grandes cadenas). */
    private void abrirBioequivalentes(Medicamento base) {
        Dialog<Void> d = new Dialog<>();
        d.setTitle("Alternativas Bioequivalentes y Genéricos");
        d.setHeaderText(base != null
                ? "Sustitutos con el mismo principio activo: " + base.getPrincipioActivo() + " (" + base.getNombre() + ")"
                : "Búsqueda de alternativas genéricas por principio activo");
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ThemeManager.aplicar(d.getDialogPane());

        TextField filtro = new TextField(base != null ? base.getPrincipioActivo() : "");
        filtro.setPromptText("Escriba el principio activo (ej. Paracetamol, Ibuprofeno, Amoxicilina)...");
        filtro.getStyleClass().add("input");

        TableView<Medicamento> tablaAlt = new TableView<>();
        tablaAlt.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tablaAlt.getColumns().add(colMed("Código", Medicamento::getCodigo));
        tablaAlt.getColumns().add(colMed("Medicamento", Medicamento::getNombre));
        tablaAlt.getColumns().add(colMed("Principio Activo", Medicamento::getPrincipioActivo));
        tablaAlt.getColumns().add(colMed("Presentación", Medicamento::getPresentacion));
        tablaAlt.getColumns().add(colMed("Precio", m -> Ui.dinero(m.getPrecio())));
        tablaAlt.getColumns().add(colMed("Stock", m -> String.valueOf(m.getStock())));
        tablaAlt.getColumns().add(colMed("Vence (FEFO)", m -> m.getLoteProximo() == null ? "-" : m.getLoteProximo().getFechaVencimiento().toString()));

        javafx.collections.ObservableList<Medicamento> listaAlt = javafx.collections.FXCollections.observableArrayList();
        tablaAlt.setItems(listaAlt);

        Runnable buscar = () -> {
            String q = filtro.getText() == null ? "" : filtro.getText().trim().toLowerCase(java.util.Locale.ROOT);
            listaAlt.setAll(Estado.medicamentos.stream()
                    .filter(m -> !q.isEmpty() && m.getPrincipioActivo().toLowerCase(java.util.Locale.ROOT).contains(q))
                    .sorted((a, b) -> Double.compare(a.getPrecio(), b.getPrecio()))
                    .toList());
        };
        filtro.textProperty().addListener((o, a, b) -> buscar.run());
        buscar.run();

        Button btnAgregarAlt = Ui.boton("＋ Agregar seleccionado a la orden", "primary-btn", () -> {
            Medicamento sel = tablaAlt.getSelectionModel().getSelectedItem();
            if (sel != null) {
                agregar(sel);
                d.close();
            }
        });
        btnAgregarAlt.disableProperty().bind(tablaAlt.getSelectionModel().selectedItemProperty().isNull());

        VBox content = new VBox(12,
                new VBox(4, Ui.label("PRINCIPIO ACTIVO", "field-label"), filtro),
                Ui.label("Alternativas ordenadas por precio (del más económico al más costoso) para ofrecer opciones de ahorro al paciente.", "muted"),
                tablaAlt,
                btnAgregarAlt);
        content.setPrefWidth(680);
        content.setPrefHeight(380);
        d.getDialogPane().setContent(content);
        d.showAndWait();
    }

    private TableColumn<Medicamento, String> colMed(String titulo, java.util.function.Function<Medicamento, String> f) {
        TableColumn<Medicamento, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new javafx.beans.property.SimpleStringProperty(f.apply(cd.getValue())));
        return c;
    }

    /** Escritorio: 3 columnas + orden lateral. Tableta: 2 columnas y orden más angosta. Teléfono: 1 columna y la orden debajo, con scroll. */
    private void aplicarModo(Modo m) {
        columnas = m == Modo.ESCRITORIO ? 3 : m == Modo.TABLETA ? 2 : 1;
        grid.getColumnConstraints().clear();
        for (int i = 0; i < columnas; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / columnas);
            cc.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(cc);
        }
        if (m == Modo.TELEFONO) {
            orden.setMinWidth(0);
            orden.setPrefWidth(Region.USE_COMPUTED_SIZE);
            orden.setMaxWidth(Double.MAX_VALUE);
            catalogo.setMinHeight(430);
            catalogo.setPrefHeight(430);
            scrollCarrito.setMinHeight(170);
            scrollCarrito.setPrefHeight(240);
            VBox.setVgrow(scrollCarrito, Priority.NEVER);
            ScrollPane sp = new ScrollPane(new VBox(14, catalogo, orden));
            sp.setFitToWidth(true);
            sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            getChildren().setAll(sp);
        } else {
            double w = m == Modo.ESCRITORIO ? 400 : 330;
            orden.setPrefWidth(w);
            orden.setMinWidth(w);
            orden.setMaxWidth(w);
            catalogo.setMinHeight(Region.USE_COMPUTED_SIZE);
            catalogo.setPrefHeight(Region.USE_COMPUTED_SIZE);
            scrollCarrito.setMinHeight(Region.USE_COMPUTED_SIZE);
            scrollCarrito.setPrefHeight(Region.USE_COMPUTED_SIZE);
            VBox.setVgrow(scrollCarrito, Priority.ALWAYS);
            getChildren().setAll(new HBox(16, catalogo, orden));
        }
        construirGrid();
    }

    @Override
    public void refrescar() {
        String actual = cmbCategoria.getValue();
        cmbCategoria.getItems().setAll("Todas las Categorías");
        Estado.medicamentos.stream().map(m -> m.getCategoria().getNombre()).distinct().sorted()
                .forEach(cmbCategoria.getItems()::add);
        cmbCategoria.setValue(actual != null && cmbCategoria.getItems().contains(actual) ? actual : "Todas las Categorías");
        construirGrid();
        refrescarCarrito();
    }

    /** Navegación a secciones del POS desde submenús. */
    public void irASeccion(String seccion) {
        if ("productos".equalsIgnoreCase(seccion)) {
            txtBuscar.requestFocus();
        } else if ("carrito".equalsIgnoreCase(seccion)) {
            if (scrollCarrito != null) scrollCarrito.requestFocus();
        } else if ("pagos".equalsIgnoreCase(seccion)) {
            btnEfectivo.requestFocus();
        }
    }
}
