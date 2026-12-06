package com.unev.farmjm.ui;

import com.unev.farmjm.Estado;
import com.unev.farmjm.security.Accion;
import com.unev.farmjm.security.Modulo;
import com.unev.farmjm.security.Permisos;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Ventana principal: menú + barra superior + contenido.
 * El menú solo muestra los módulos que el rol puede ver y se adapta al tamaño:
 * escritorio (menú lateral completo), tableta (menú lateral compacto) y teléfono (barra inferior).
 */
public class AppShell extends BorderPane {

    public static final String DASHBOARD = "Dashboard";
    public static final String POS = "Facturación";
    public static final String INVENTARIO = "Inventario & Lotes";
    public static final String COMPRAS = "Compras";
    public static final String CLIENTES = "Clientes";
    public static final String APERTURA_CAJA = "Apertura de Caja";
    public static final String CAJA = "Arqueo & Cierre de Caja";
    public static final String RECETAS = "Recetas / Controlados";
    public static final String DEVOLUCIONES = "Devoluciones (NC)";
    public static final String REPORTES = "Reportes";
    public static final String USUARIOS = "Usuarios y Roles";
    public static final String AUDITORIA = "Auditoría & Logs";

    private final Map<String, Node> vistas = new LinkedHashMap<>();
    private final Map<String, Button> botones = new LinkedHashMap<>();
    private final List<Node> soloEscritorio = new ArrayList<>();
    private final StackPane contenido = new StackPane();
    private final Label titulo = Ui.label("", "top-title");
    private final Label fecha = Ui.label("", "top-date");
    private final Label badgeInventario = Ui.label("", "nav-badge");
    private final VBox menu = new VBox(6);
    private final ScrollPane menuScroll = new ScrollPane(menu);
    private final Region sidebarSpacer = new Region();
    private final HBox barraNav = new HBox(4);
    private final ScrollPane barraInferior = new ScrollPane(barraNav);
    private final HBox menuSuperior = new HBox(4);
    private final ScrollPane menuSuperiorScroll = new ScrollPane(menuSuperior);
    private final Map<MenuButton, List<RutaMenu>> rutasMenuSuperior = new LinkedHashMap<>();
    private Button botonInicioMenuSuperior;
    private final HBox atajos = new HBox(10);
    private final Map<String, Button> botonesSubmenu = new LinkedHashMap<>();
    private final Map<String, VBox> submenus = new LinkedHashMap<>();
    private final Map<String, Label> flechas = new LinkedHashMap<>();
    private final Map<String, String> seleccionSubmenu = new LinkedHashMap<>();
    private final Button btnMenu = new Button("☰");
    private final Label estadoBd;
    private Button btnSalir;
    private PosView pos;
    private VBox sidebar;
    private String grupoExpandido = DASHBOARD;
    private String actual = DASHBOARD;

    public AppShell(Runnable alCerrarSesion) {
        agregar(DASHBOARD, "🏠", Modulo.DASHBOARD, DashboardView::new);
        agregar(POS, "🛒", Modulo.POS, () -> pos = new PosView());
        agregar(APERTURA_CAJA, "🔓", Modulo.CAJA, AperturaCajaView::new);
        agregar(CAJA, "🏛", Modulo.CAJA, CajaView::new);
        agregar(INVENTARIO, "📦", Modulo.INVENTARIO, InventarioView::new);
        agregar(COMPRAS, "🧾", Modulo.COMPRAS, ComprasView::new);
        agregar(CLIENTES, "👥", Modulo.CLIENTES, ClientesView::new);
        agregar(RECETAS, "📄", Modulo.RECETAS, RecetasView::new);
        agregar(DEVOLUCIONES, "↩", Modulo.DEVOLUCIONES, DevolucionesView::new);
        agregar(REPORTES, "📊", Modulo.REPORTES, ReportesView::new);
        agregar(USUARIOS, "🔑", Modulo.USUARIOS, UsuariosView::new);
        agregar(AUDITORIA, "🛡", Modulo.AUDITORIA, AuditoriaView::new);

        estadoBd = Ui.label(Estado.conectadoBD ? "● MySQL conectado" : "● Sin conexión", Estado.conectadoBD ? "status-ok" : "status-demo");
        sidebar = construirSidebar(alCerrarSesion);
        setTop(new VBox(construirTopbar(), construirMenuSuperior()));
        contenido.setPadding(new Insets(18));
        setCenter(contenido);

        barraInferior.setFitToHeight(true);
        barraInferior.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        barraInferior.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        barraInferior.getStyleClass().add("bottom-scroll");
        barraNav.getStyleClass().add("bottom-nav");
        barraNav.setAlignment(Pos.CENTER_LEFT);

        Responsive.alCambiar(this::aplicarModo);
        mostrar(DASHBOARD);
    }

    private void agregar(String nombre, String icono, Modulo modulo, Supplier<Node> fabrica) {
        if (!Permisos.puede(Estado.usuario, modulo, Accion.VER)) return;   // el menú solo muestra lo permitido
        vistas.put(nombre, fabrica.get());
        botones.put(nombre, navBtn(nombre, icono));
    }

    public void mostrar(String nombre) {
        Node v = vistas.get(nombre);
        if (v == null) return;   // el rol no tiene acceso a ese módulo
        actual = nombre;
        if (v instanceof Refrescable r) r.refrescar();
        contenido.getChildren().setAll(v);
        titulo.setText(nombre);
        grupoExpandido = opcionesSubmenu(nombre).isEmpty() ? null : nombre;
        aplicarEstadoSubmenus();
        botones.forEach((k, b) -> {
            b.getStyleClass().remove("nav-active");
            if (k.equals(nombre)) b.getStyleClass().add("nav-active");
        });
        actualizarSubmenuActivo();
        actualizarMenuSuperiorActivo(nombre);
        int alertas = Estado.alertas().size();
        badgeInventario.setText(String.valueOf(alertas));
        badgeInventario.setVisible(alertas > 0);
    }

    /** Atajo F2: en el POS procesa la factura; en otra pantalla vuelve al POS. */
    public void atajoF2() {
        if (pos == null) return;
        if (POS.equals(actual)) pos.procesar(); else mostrar(POS);
    }

    // ------------------------------------------------------------ adaptación al tamaño
    private void aplicarModo(Modo m) {
        boolean compacto = m != Modo.ESCRITORIO;
        boolean telefono = m == Modo.TELEFONO;
        boolean escritorio = m == Modo.ESCRITORIO;
        sidebar.getStyleClass().remove("sidebar-compact");
        if (compacto) sidebar.getStyleClass().add("sidebar-compact");
        for (Node n : soloEscritorio) {
            n.setVisible(!compacto);
            n.setManaged(!compacto);
        }
        if (telefono) {
            barraNav.getChildren().setAll(botones.values());
            setLeft(null);
            setBottom(barraInferior);
        } else {
            menu.getChildren().setAll(nodosMenuLateral());
            setBottom(null);
            setLeft(sidebar);
        }
        // En escritorio la navegación principal usa los desplegables superiores;
        // en tableta conserva la barra lateral y en teléfono la barra inferior.
        menuSuperiorScroll.setVisible(escritorio);
        menuSuperiorScroll.setManaged(escritorio);
        menuScroll.setVisible(!escritorio && !telefono);
        menuScroll.setManaged(!escritorio && !telefono);
        sidebarSpacer.setVisible(escritorio);
        sidebarSpacer.setManaged(escritorio);
        aplicarEstadoSubmenus();
        atajos.setVisible(!compacto);
        atajos.setManaged(!compacto);
        fecha.setVisible(!telefono);
        fecha.setManaged(!telefono);
        estadoBd.setVisible(!telefono);
        estadoBd.setManaged(!telefono);
        btnMenu.setVisible(!compacto);
        btnMenu.setManaged(!compacto);
        sidebar.setVisible(true);
        sidebar.setManaged(true);
        if (btnSalir != null) btnSalir.setText(compacto ? "⎋" : "⎋ Cerrar sesión");
        contenido.setPadding(new Insets(m == Modo.ESCRITORIO ? 18 : m == Modo.TABLETA ? 14 : 8));
    }

    // ------------------------------------------------------------ barra lateral
    private VBox construirSidebar(Runnable alCerrarSesion) {
        StackPane logo = LogoFarmJM.capsulaCercana(42);
        VBox titulos = new VBox(1, Ui.label("FarmJM", "brand-title"), Ui.label("Tu salud, siempre cerca", "brand-sub"));
        soloEscritorio.add(titulos);
        HBox marca = new HBox(12, logo, titulos);
        marca.setAlignment(Pos.CENTER_LEFT);
        marca.setPadding(new Insets(4, 6, 8, 6));

        // Tarjeta de caja (solo visible si el rol tiene acceso al módulo Caja)
        boolean puedeCaja = Permisos.puede(Estado.usuario, Modulo.CAJA, Accion.VER);
        Circle punto = new Circle(4.5);
        Label cajaTitulo = Ui.label("", "caja-title");
        Label cajaSub = Ui.label("", "caja-sub");
        Label cajaBadge = Ui.label("", "caja-badge");
        HBox cajaCard = new HBox(8, punto, new VBox(2, cajaTitulo, cajaSub), Ui.espacio(), cajaBadge);
        cajaCard.setAlignment(Pos.CENTER_LEFT);
        cajaCard.getStyleClass().add("caja-card");
        cajaCard.setPadding(new Insets(11, 10, 11, 12));
        if (puedeCaja) {
            soloEscritorio.add(cajaCard);
            Runnable actualizarCaja = () -> {
                boolean ab = Estado.cajaAbierta.get();
                punto.getStyleClass().removeAll("dot-ok", "dot-bad");
                punto.getStyleClass().add(ab ? "dot-ok" : "dot-bad");
                cajaTitulo.setText(ab ? "Caja Abierta" : "Caja Cerrada");
                cajaSub.setText(String.format(Locale.US, "Monto base: RD$ %,.0f", Estado.caja.getMontoBase()));
                cajaBadge.setText(String.format("#%03d", Estado.caja.getIdCaja()));
            };
            Estado.cajaAbierta.addListener((o, a, b) -> actualizarCaja.run());
            actualizarCaja.run();
        } else {
            cajaCard.setVisible(false);
            cajaCard.setManaged(false);
        }

        menu.setPadding(new Insets(8, 0, 0, 0));
        menu.getChildren().setAll(nodosMenuLateral());
        menuScroll.setFitToWidth(true);
        menuScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        menuScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        menuScroll.getStyleClass().add("sidebar-menu-scroll");
        VBox.setVgrow(menuScroll, Priority.ALWAYS);

        // Tarjeta de usuario
        String nom = Estado.usuario.getNombre();
        String ape = Estado.usuario.getApellido();
        String iniciales = (nom != null && !nom.isEmpty() ? nom.substring(0, 1) : "")
                + (ape != null && !ape.isEmpty() ? ape.substring(0, 1) : "");
        VBox info = new VBox(1, Ui.label(Estado.usuario.getNombreCompleto(), "user-name"),
                Ui.label(Estado.usuario.getRol().getNombre() + (Estado.usuario.getLicencia() == null ? "" : " / " + Estado.usuario.getLicencia()), "user-role"));
        soloEscritorio.add(info);
        HBox usuario = new HBox(10, Ui.label(iniciales, "avatar"), info);
        usuario.setAlignment(Pos.CENTER_LEFT);
        usuario.getStyleClass().add("user-card");
        usuario.setPadding(new Insets(12));
        Button salir = Ui.boton("⎋ Cerrar sesión", "logout-btn", alCerrarSesion);
        btnSalir = salir;
        salir.setMaxWidth(Double.MAX_VALUE);
        salir.setTooltip(new Tooltip("Cerrar sesión"));
        Label version = Ui.label("Farmacia JM v2.0 • RNC: 1-30-88941-2", "version");
        soloEscritorio.add(version);
        VBox pie = new VBox(8, usuario, salir, version);
        pie.setAlignment(Pos.CENTER);

        VBox.setVgrow(sidebarSpacer, Priority.ALWAYS);
        VBox sb = new VBox(12, marca, cajaCard, menuScroll, sidebarSpacer, pie);
        sb.getStyleClass().add("sidebar");
        sb.setPadding(new Insets(18, 14, 14, 14));
        return sb;
    }

    private Button navBtn(String nombre, String icono) {
        Label texto = new Label(nombre);
        soloEscritorio.add(texto);
        HBox g = new HBox(10, Ui.label(icono, "nav-icon"), texto);
        if (!opcionesSubmenu(nombre).isEmpty()) {
            g.getChildren().add(Ui.espacio());
            Label flecha = Ui.label("⌄", "nav-chevron");
            flechas.put(nombre, flecha);
            soloEscritorio.add(flecha);
            g.getChildren().add(flecha);
        }
        if (INVENTARIO.equals(nombre)) {
            g.getChildren().addAll(Ui.espacio(), badgeInventario);
            soloEscritorio.add(badgeInventario);
        }
        g.setAlignment(Pos.CENTER_LEFT);
        Button b = new Button();
        b.setGraphic(g);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setTooltip(new Tooltip(nombre));
        b.setOnAction(e -> {
            if (!opcionesSubmenu(nombre).isEmpty()) alternarGrupo(nombre);
            else mostrar(nombre);
        });
        return b;
    }

    /** Convierte cada módulo visible para el rol en un grupo acordeón. */
    private List<Node> nodosMenuLateral() {
        List<Node> nodos = new ArrayList<>();
        for (Map.Entry<String, Button> entrada : botones.entrySet()) {
            String modulo = entrada.getKey();
            List<OpcionSubmenu> opciones = opcionesSubmenu(modulo);
            if (!opciones.isEmpty()) {
                VBox submenu = submenus.computeIfAbsent(modulo, this::construirSubmenu);
                VBox grupo = new VBox(2, entrada.getValue(), submenu);
                grupo.getStyleClass().add("nav-group");
                nodos.add(grupo);
            } else nodos.add(entrada.getValue());
        }
        aplicarEstadoSubmenus();
        return nodos;
    }

    private VBox construirSubmenu(String modulo) {
        VBox sub = new VBox(3);
        sub.getStyleClass().add("nav-submenu");
        List<OpcionSubmenu> opciones = opcionesSubmenu(modulo);
        if (!opciones.isEmpty()) seleccionSubmenu.putIfAbsent(modulo, opciones.get(0).id());
        for (OpcionSubmenu opcion : opciones) {
            agregarOpcionSubmenu(sub, modulo, opcion);
        }
        return sub;
    }

    private void agregarOpcionSubmenu(VBox submenu, String modulo, OpcionSubmenu opcion) {
        String clave = claveSubmenu(modulo, opcion.id());
        Label tituloSub = Ui.label(opcion.titulo(), "nav-sub-title");
        Label descripcionSub = Ui.label(opcion.detalle(), "nav-sub-detail");
        Button boton = new Button();
        boton.setGraphic(new VBox(2, tituloSub, descripcionSub));
        boton.setAccessibleText(opcion.titulo() + ". " + opcion.detalle());
        boton.setMaxWidth(Double.MAX_VALUE);
        boton.getStyleClass().add("nav-sub-btn");
        boton.setOnAction(e -> abrirOpcionSubmenu(modulo, opcion));
        botonesSubmenu.put(clave, boton);
        soloEscritorio.add(boton);
        submenu.getChildren().add(boton);
    }

    private void alternarGrupo(String modulo) {
        if (!modulo.equals(actual)) {
            mostrar(modulo);
            return;
        }
        grupoExpandido = modulo.equals(grupoExpandido) ? null : modulo;
        aplicarEstadoSubmenus();
    }

    private void abrirOpcionSubmenu(String modulo, OpcionSubmenu opcion) {
        if (!modulo.equals(actual)) mostrar(modulo);
        else {
            grupoExpandido = modulo;
            aplicarEstadoSubmenus();
        }
        seleccionSubmenu.put(modulo, opcion.id());
        actualizarSubmenuActivo();
        despacharSeccion(modulo, opcion.destino());
    }

    private void despacharSeccion(String vista, String seccion) {
        if (seccion == null || seccion.isBlank()) return;
        Node v = vistas.get(vista);
        if (v instanceof DashboardView dashboard) dashboard.irASeccion(seccion);
        else if (v instanceof AuditoriaView auditoria) auditoria.irATab(seccion);
        else if (v instanceof InventarioView inventario) inventario.irASeccion(seccion);
        else if (v instanceof PosView posView) posView.irASeccion(seccion);
        else if (v instanceof CajaView cajaView) cajaView.irASeccion(seccion);
        else if (v instanceof AperturaCajaView aperturaView) aperturaView.irASeccion(seccion);
        else if (v instanceof ClientesView clientesView) clientesView.irASeccion(seccion);
        else if (v instanceof ReportesView reportesView) reportesView.irASeccion(seccion);
        else if (v instanceof UsuariosView usuariosView) usuariosView.irASeccion(seccion);
        else if (v instanceof RecetasView recetasView) recetasView.irASeccion(seccion);
    }

    private String claveSubmenu(String modulo, String opcion) {
        return modulo + "::" + opcion;
    }

    private void actualizarSubmenuActivo() {
        botonesSubmenu.forEach((clave, boton) -> {
            boton.getStyleClass().remove("nav-sub-active");
            String activa = seleccionSubmenu.get(actual);
            if (clave.equals(claveSubmenu(actual, activa)))
                boton.getStyleClass().add("nav-sub-active");
        });
    }

    private void aplicarEstadoSubmenus() {
        boolean escritorio = Responsive.modo.get() == Modo.ESCRITORIO;
        submenus.forEach((modulo, submenu) -> {
            boolean visible = escritorio && modulo.equals(grupoExpandido);
            submenu.setVisible(visible);
            submenu.setManaged(visible);
        });
        flechas.forEach((modulo, flecha) -> {
            boolean expandido = modulo.equals(grupoExpandido);
            flecha.setRotate(expandido ? 0 : -90);
            Button boton = botones.get(modulo);
            if (boton != null) boton.setAccessibleText(modulo + (expandido ? ", submenú expandido" : ", submenú contraído"));
        });
    }

    private List<OpcionSubmenu> opcionesSubmenu(String modulo) {
        return switch (modulo) {
            case DASHBOARD -> List.of(
                    new OpcionSubmenu("resumen", "Resumen general", "Vista inicial", "resumen"),
                    new OpcionSubmenu("ventas", "Ventas de hoy", "Indicadores de venta", "ventas"),
                    new OpcionSubmenu("inventario", "Inventario y alertas", "Existencias críticas", "inventario"),
                    new OpcionSubmenu("actividad", "Actividad reciente", "Movimientos registrados", "actividad"));
            case POS -> List.of(
                    new OpcionSubmenu("productos", "Productos", "Búsqueda y selección", "productos"),
                    new OpcionSubmenu("carrito", "Carrito", "Cantidades y totales", "carrito"),
                    new OpcionSubmenu("pagos", "Pagos", "Efectivo, tarjeta o mixto", "pagos"));
            case APERTURA_CAJA -> List.of(
                    new OpcionSubmenu("abrir", "Abrir turno", "Registrar la apertura", "abrir"),
                    new OpcionSubmenu("fondo", "Fondo inicial", "Efectivo de apertura", "fondo"),
                    new OpcionSubmenu("estado", "Estado de caja", "Consultar el turno", "estado"));
            case CAJA -> List.of(
                    new OpcionSubmenu("arqueo", "Arqueo del turno", "Revisar efectivo esperado", "arqueo"),
                    new OpcionSubmenu("movimientos", "Movimientos de caja", "Resumen del turno", "movimientos"),
                    new OpcionSubmenu("cierre", "Cerrar caja", "Finalizar y registrar el arqueo", "cierre"));
            case INVENTARIO -> List.of(
                    new OpcionSubmenu("medicamentos", "Medicamentos", "Consultar existencias", "medicamentos"),
                    new OpcionSubmenu("lotes", "Lotes y vencimientos", "Trazabilidad de productos", "lotes"),
                    new OpcionSubmenu("ajustes", "Ajustes", "Registrar ajustes de stock", "ajustes"),
                    new OpcionSubmenu("alertas", "Alertas", "Productos y lotes críticos", "alertas"));
            case COMPRAS -> List.of(
                    new OpcionSubmenu("recepcion", "Registrar compra", "Recepción de productos", "recepcion"),
                    new OpcionSubmenu("proveedores", "Proveedores", "Asociados a las compras", "proveedores"),
                    new OpcionSubmenu("recientes", "Compras recientes", "Consultar recepciones", "recientes"));
            case CLIENTES -> List.of(
                    new OpcionSubmenu("directorio", "Directorio", "Consultar clientes", "directorio"),
                    new OpcionSubmenu("registro", "Registrar cliente", "Agregar a la cartera", "registro"),
                    new OpcionSubmenu("historial", "Historial", "Datos asociados a clientes", "historial"));
            case RECETAS -> List.of(
                    new OpcionSubmenu("recetas", "Recetas registradas", "Consultar recetas médicas", "recetas"),
                    new OpcionSubmenu("controlados", "Libro de controlados", "Psicotrópicos y estupefacientes (DNCD)", "controlados"),
                    new OpcionSubmenu("nueva", "Registrar receta", "Captura de prescripción médica", "nueva"));
            case DEVOLUCIONES -> List.of(
                    new OpcionSubmenu("nueva", "Nueva devolución", "Emitir nota de crédito", "nueva"),
                    new OpcionSubmenu("historial", "Notas de crédito", "Consultar devoluciones", "historial"));
            case REPORTES -> List.of(
                    new OpcionSubmenu("pdf", "Reporte PDF", "Filtrar por fechas", "pdf"),
                    new OpcionSubmenu("csv", "Exportar CSV", "Ventas por medicamento", "csv"));
            case USUARIOS -> List.of(
                    new OpcionSubmenu("usuarios", "Usuarios", "Cuentas y estados", "usuarios"),
                    new OpcionSubmenu("roles", "Roles y permisos", "Accesos por función", "roles"),
                    new OpcionSubmenu("2fa", "Seguridad 2FA", "Restablecer segundo factor", "2fa"));
            case AUDITORIA -> List.of(
                    new OpcionSubmenu("actividad", "Actividad del sistema", "Cambios y operaciones", "actividad"),
                    new OpcionSubmenu("accesos", "Bitácora de accesos", "Inicios exitosos y fallidos", "accesos"));
            default -> List.of();
        };
    }

    private record OpcionSubmenu(String id, String titulo, String detalle, String destino) { }

    // ------------------------------------------------------------ barra superior
    private HBox construirTopbar() {
        btnMenu.getStyleClass().add("menu-btn");
        btnMenu.setOnAction(e -> {
            boolean v = !sidebar.isVisible();
            sidebar.setVisible(v);
            sidebar.setManaged(v);
        });

        atajos.getChildren().addAll(kbd("F2", "Facturar"), kbd("F4", "Arqueo"), kbd("F8", "Inventario"));
        atajos.getStyleClass().add("shortcuts");
        atajos.setAlignment(Pos.CENTER);
        atajos.setPadding(new Insets(6, 14, 6, 14));

        Label rol = Ui.label(Estado.usuario.getRol().getNombre(), "role-chip");
        Button btnTema = ThemeManager.botonTema();

        HBox top = new HBox(14, btnMenu, titulo, Ui.label("•", "top-date"), fecha, Ui.espacio(), btnTema, estadoBd, rol, atajos);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("topbar");
        top.setPadding(new Insets(10, 22, 10, 18));
        top.setMinHeight(58);

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("d/M/yy, h:mm a", new Locale("es", "DO"));
        Runnable tick = () -> fecha.setText(LocalDateTime.now().format(fmt));
        tick.run();
        Timeline reloj = new Timeline(new KeyFrame(Duration.seconds(20), e -> tick.run()));
        reloj.setCycleCount(Timeline.INDEFINITE);
        reloj.play();
        return top;
    }

    /** Navegación superior tipo menú desplegable de la propuesta 3. */
    private ScrollPane construirMenuSuperior() {
        menuSuperior.getStyleClass().add("top-nav");
        menuSuperior.setAlignment(Pos.CENTER_LEFT);
        menuSuperior.setPadding(new Insets(2, 14, 2, 14));
        menuSuperiorScroll.setContent(menuSuperior);
        menuSuperiorScroll.setFitToHeight(true);
        menuSuperiorScroll.setFitToWidth(false);
        menuSuperiorScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        menuSuperiorScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        menuSuperiorScroll.getStyleClass().add("top-nav-scroll");

        List<GrupoMenu> grupos = List.of(
                new GrupoMenu("Inicio", List.of(
                        new RutaMenu("Dashboard general", DASHBOARD, ""),
                        new RutaMenu("Resumen de indicadores", DASHBOARD, "resumen"),
                        new RutaMenu("Ventas de hoy", DASHBOARD, "ventas"),
                        new RutaMenu("Inventario y alertas", DASHBOARD, "inventario"),
                        new RutaMenu("Actividad reciente", DASHBOARD, "actividad"))),
                new GrupoMenu("Inventario", List.of(
                        new RutaMenu("Medicamentos y existencias", INVENTARIO, "medicamentos"),
                        new RutaMenu("Lotes y vencimientos", INVENTARIO, "lotes"),
                        new RutaMenu("Ajustes de inventario", INVENTARIO, "ajustes"),
                        new RutaMenu("Alertas críticas (≤ 90 días)", INVENTARIO, "alertas"))),
                new GrupoMenu("Compras", List.of(
                        new RutaMenu("Registrar compra y recepción", COMPRAS, "recepcion"))),
                new GrupoMenu("Facturación", List.of(
                        new RutaMenu("Nueva venta (POS)", POS, "productos"),
                        new RutaMenu("Apertura de caja", APERTURA_CAJA, "abrir"),
                        new RutaMenu("Arqueo y cierre de caja", CAJA, "arqueo"))),
                new GrupoMenu("Operaciones", List.of(
                        new RutaMenu("Directorio de clientes", CLIENTES, "directorio"),
                        new RutaMenu("Nuevo cliente", CLIENTES, "registro"),
                        new RutaMenu("Recetas y controlados (DNCD)", RECETAS, "controlados"),
                        new RutaMenu("Registrar receta médica", RECETAS, "nueva"),
                        new RutaMenu("Devoluciones (NC)", DEVOLUCIONES, "nueva"))),
                new GrupoMenu("Reportes", List.of(
                        new RutaMenu("Reporte PDF", REPORTES, "pdf"),
                        new RutaMenu("Exportar CSV", REPORTES, "csv"),
                        new RutaMenu("Auditoría del sistema", AUDITORIA, "actividad"),
                        new RutaMenu("Bitácora de accesos", AUDITORIA, "accesos"))),
                new GrupoMenu("Administración", List.of(
                        new RutaMenu("Usuarios y roles", USUARIOS, "usuarios"),
                        new RutaMenu("Restablecer 2FA", USUARIOS, "2fa")))
        );

        for (GrupoMenu grupo : grupos) {
            List<RutaMenu> permitidas = grupo.rutas().stream().filter(r -> vistas.containsKey(r.vista())).toList();
            if (permitidas.isEmpty()) continue;
            if ("Inicio".equals(grupo.titulo())) {
                botonInicioMenuSuperior = new Button("Inicio");
                botonInicioMenuSuperior.getStyleClass().add("top-menu-button");
                botonInicioMenuSuperior.setAccessibleText("Inicio, abrir dashboard");
                botonInicioMenuSuperior.setOnAction(e -> navegarMenuSuperior(new RutaMenu("Inicio", DASHBOARD, "")));
                menuSuperior.getChildren().add(botonInicioMenuSuperior);
                continue;
            }
            MenuButton boton = new MenuButton(grupo.titulo());
            boton.getStyleClass().add("top-menu-button");
            boton.setAccessibleText(grupo.titulo() + ", menú desplegable");
            for (RutaMenu ruta : permitidas) {
                MenuItem item = new MenuItem(ruta.etiqueta());
                item.setOnAction(e -> navegarMenuSuperior(ruta));
                boton.getItems().add(item);
            }
            rutasMenuSuperior.put(boton, permitidas);
            menuSuperior.getChildren().add(boton);
        }
        menuSuperiorScroll.setPrefHeight(42);
        return menuSuperiorScroll;
    }

    private void navegarMenuSuperior(RutaMenu ruta) {
        mostrar(ruta.vista());
        despacharSeccion(ruta.vista(), ruta.seccion());
        actualizarMenuSuperiorActivo(ruta.vista());
    }

    private void actualizarMenuSuperiorActivo(String vistaActual) {
        if (botonInicioMenuSuperior != null) {
            botonInicioMenuSuperior.getStyleClass().remove("top-menu-active");
            if (DASHBOARD.equals(vistaActual)) botonInicioMenuSuperior.getStyleClass().add("top-menu-active");
        }
        rutasMenuSuperior.forEach((boton, rutas) -> {
            boton.getStyleClass().remove("top-menu-active");
            if (rutas.stream().anyMatch(r -> r.vista().equals(vistaActual)))
                boton.getStyleClass().add("top-menu-active");
        });
    }

    private record GrupoMenu(String titulo, List<RutaMenu> rutas) { }
    private record RutaMenu(String etiqueta, String vista, String seccion) { }

    private HBox kbd(String tecla, String texto) {
        HBox h = new HBox(5, Ui.label(tecla, "kbd"), Ui.label(texto, "kbd-label"));
        h.setAlignment(Pos.CENTER);
        return h;
    }
}
