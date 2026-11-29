package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.model.Caja;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import com.unev.farmjm.service.CajaService;
import com.unev.farmjm.util.Async;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Pantalla independiente para abrir la caja del usuario autenticado. */
public class AperturaCajaView extends VBox implements Refrescable {

    private final Label estado = Ui.label("", "h1");
    private final Label cajero = new Label();
    private final Label ultimaApertura = new Label();
    private final TextField fondoInicial = new TextField(String.format(java.util.Locale.US, "%.2f", CajaService.MONTO_BASE));
    private final Button btnAbrir = new Button("Abrir caja");
    private final CajaService servicio = new CajaService();

    public AperturaCajaView() {
        setSpacing(14);
        GridPane datos = new GridPane();
        datos.setHgap(24);
        datos.setVgap(12);
        datos.addRow(0, Ui.label("CAJERO", "field-label"), cajero);
        datos.addRow(1, Ui.label("ÚLTIMA APERTURA", "field-label"), ultimaApertura);

        fondoInicial.setPromptText("Fondo inicial en RD$");
        fondoInicial.getStyleClass().add("input");
        btnAbrir.getStyleClass().add("primary-btn");
        btnAbrir.setOnAction(e -> abrir());

        VBox panel = new VBox(14, estado, datos,
                Ui.label("FONDO INICIAL (RD$)", "field-label"), fondoInicial, btnAbrir);
        panel.getStyleClass().add("panel");
        panel.setPadding(new Insets(22));
        panel.setMaxWidth(520);

        getChildren().addAll(Ui.label("Apertura de Caja", "h1"),
                Ui.label("Registra el fondo con el que comienza el turno. La facturación se habilita cuando la caja está abierta.", "muted"),
                panel);
        refrescar();
    }

    private void abrir() {
        double monto;
        try {
            monto = Double.parseDouble(fondoInicial.getText().trim().replace(",", ""));
            if (!Double.isFinite(monto) || monto < 0) throw new NumberFormatException();
        } catch (NumberFormatException ex) {
            Ui.info("Monto inválido", "Escriba un fondo inicial numérico igual o mayor que cero.");
            return;
        }

        btnAbrir.setDisable(true);
        Async.run(() -> servicio.abrir(Estado.usuario, monto),
                caja -> {
                    Estado.caja = caja;
                    Estado.ventasEfectivo = 0;
                    Estado.cajaAbierta.set(true);
                    refrescar();
                },
                ex -> { btnAbrir.setDisable(false); Ui.error(Async.mensaje(ex)); });
    }

    @Override
    public void refrescar() {
        Caja caja = Estado.caja;
        boolean abierta = Estado.cajaAbierta.get();
        cajero.setText(Estado.usuario.getNombreCompleto());
        ultimaApertura.setText(caja == null || caja.getIdCaja() == 0
                ? "Sin aperturas anteriores"
                : caja.getApertura().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy h:mm a")));
        estado.setText(abierta
                ? String.format("Caja #%03d abierta", caja.getIdCaja())
                : "Caja cerrada: lista para iniciar un turno");
        fondoInicial.setDisable(abierta);
        boolean puedeAbrir = !abierta && Permisos.puede(Estado.usuario, Modulo.CAJA, Accion.CREAR);
        btnAbrir.setDisable(!puedeAbrir);
        btnAbrir.setVisible(puedeAbrir);
        btnAbrir.setManaged(puedeAbrir);
    }

    /** Enfoque desde submenú. */
    public void irASeccion(String seccion) {
        fondoInicial.requestFocus();
    }
}
