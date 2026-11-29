package com.unev.farmjm.ui;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.prefs.Preferences;
import java.util.concurrent.TimeUnit;

/** Tema claro/oscuro, con seguimiento de la preferencia visual del sistema. */
public final class ThemeManager {

    private enum Modo { SISTEMA, CLARO, OSCURO }

    private static final String CLASE_OSCURA = "tema-oscuro";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);
    private static final List<Button> botones = new ArrayList<>();
    private static final Set<Node> raices = Collections.newSetFromMap(new WeakHashMap<>());
    private static Scene scene;
    private static Modo modo = leerModo();
    private static boolean oscuroActual;
    private static boolean temaInicializado;

    private ThemeManager() { }

    public static void iniciar(Scene escena) {
        scene = escena;
        scene.rootProperty().addListener((obs, anterior, nuevo) -> aplicar(nuevo));
        aplicar(scene.getRoot());

        Timeline detector = new Timeline(new KeyFrame(Duration.seconds(5), e -> {
            if (modo == Modo.SISTEMA) aplicar(scene.getRoot());
        }));
        detector.setCycleCount(Timeline.INDEFINITE);
        detector.play();
    }

    /** Botón único que recorre Sistema → Oscuro → Claro → Sistema. */
    public static Button botonTema() {
        Button boton = new Button();
        boton.getStyleClass().add("theme-toggle");
        boton.setAccessibleText("Cambiar modo de color");
        boton.setOnAction(e -> siguienteModo());
        botones.add(boton);
        actualizarBotones();
        return boton;
    }

    /** Aplica la selección a raíces de ventanas modales además de la ventana principal. */
    public static void aplicar(Node raiz) {
        raices.add(raiz);
        boolean oscuro = modo == Modo.OSCURO || (modo == Modo.SISTEMA && sistemaOscuro());
        for (Node nodo : raices) {
            if (oscuro) {
                if (!nodo.getStyleClass().contains(CLASE_OSCURA)) nodo.getStyleClass().add(CLASE_OSCURA);
            } else {
                nodo.getStyleClass().remove(CLASE_OSCURA);
            }
        }
        if (!temaInicializado || oscuro != oscuroActual) {
            oscuroActual = oscuro;
            temaInicializado = true;
            Application.setUserAgentStylesheet(oscuro
                    ? new PrimerDark().getUserAgentStylesheet()
                    : new PrimerLight().getUserAgentStylesheet());
        }
        actualizarBotones();
    }

    private static void siguienteModo() {
        modo = switch (modo) {
            case SISTEMA -> Modo.OSCURO;
            case OSCURO -> Modo.CLARO;
            case CLARO -> Modo.SISTEMA;
        };
        PREFS.put("modo-color", modo.name());
        if (scene != null) aplicar(scene.getRoot());
    }

    private static void actualizarBotones() {
        String icono = oscuroActual ? "☾" : "☀";
        String descripcion = switch (modo) {
            case SISTEMA -> "Automático: siguiendo el tema del sistema";
            case CLARO -> "Modo claro activado";
            case OSCURO -> "Modo oscuro activado";
        };
        for (Button boton : botones) {
            boton.setText(icono);
            boton.setTooltip(new Tooltip(descripcion + ". Pulsa para cambiar (Sistema → Oscuro → Claro)."));
        }
    }

    private static Modo leerModo() {
        try { return Modo.valueOf(PREFS.get("modo-color", "SISTEMA")); }
        catch (IllegalArgumentException ex) { return Modo.SISTEMA; }
    }

    private static boolean sistemaOscuro() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                String salida = ejecutar("reg", "query",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                        "/v", "AppsUseLightTheme");
                return salida.matches("(?is).*AppsUseLightTheme\\s+REG_DWORD\\s+0x0\\b.*");
            }
            if (os.contains("mac")) {
                return ejecutar("defaults", "read", "-g", "AppleInterfaceStyle").trim().equalsIgnoreCase("Dark");
            }
            if (os.contains("linux")) {
                String valor = ejecutar("gsettings", "get", "org.gnome.desktop.interface", "color-scheme");
                return valor.toLowerCase(Locale.ROOT).contains("dark");
            }
        } catch (IOException | InterruptedException | RuntimeException ignored) {
            // Si el sistema no expone su preferencia, el tema claro es el valor seguro.
        }
        return false;
    }

    private static String ejecutar(String... comando) throws IOException, InterruptedException {
        Process proceso = new ProcessBuilder(comando).redirectErrorStream(true).start();
        if (!proceso.waitFor(2, TimeUnit.SECONDS)) {
            proceso.destroyForcibly();
            return "";
        }
        return new String(proceso.getInputStream().readAllBytes());
    }
}
