package com.unev.farmjm.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;
import javafx.scene.Group;
import javafx.scene.transform.Rotate;

/** Las dos marcas aprobadas: cruz botánica en acceso y cápsula en la página principal. */
final class LogoFarmJM {
    private LogoFarmJM() { }

    static StackPane cruzBotanica(double size) {
        Pane dibujo = lienzo(size);
        Rectangle fondo = new Rectangle(0, 0, size, size);
        fondo.setArcWidth(size * .42); fondo.setArcHeight(size * .42);
        fondo.setFill(Color.web("#10243A"));
        Rectangle vertical = new Rectangle(size * .42, size * .16, size * .16, size * .67);
        Rectangle horizontal = new Rectangle(size * .16, size * .42, size * .67, size * .16);
        vertical.setFill(Color.web("#25B6A5")); horizontal.setFill(Color.web("#25B6A5"));
        Path hoja = new Path(new MoveTo(size * .66, size * .15),
                new CubicCurveTo(size * .84, size * .15, size * .90, size * .23, size * .91, size * .37),
                new CubicCurveTo(size * .77, size * .36, size * .69, size * .29, size * .66, size * .15),
                new ClosePath());
        hoja.setFill(Color.web("#C7F3D2"));
        Line nervadura = new Line(size * .70, size * .19, size * .86, size * .34);
        nervadura.setStroke(Color.web("#247E70")); nervadura.setStrokeWidth(size * .025);
        dibujo.getChildren().addAll(fondo, vertical, horizontal, hoja, nervadura);
        return envolver(size, dibujo);
    }

    static StackPane capsulaCercana(double size) {
        Pane dibujo = lienzo(size);
        Circle fondo = new Circle(size / 2, size / 2, size * .49, Color.web("#E5F7F3"));
        double x = size * .31, y = size * .21, w = size * .38, h = size * .60;
        Group capsula = new Group();
        Rectangle cuerpo = new Rectangle(x, y, w, h);
        cuerpo.setFill(Color.WHITE);
        cuerpo.setArcWidth(w); cuerpo.setArcHeight(w);
        Path mitad = new Path(new MoveTo(x, y + h * .50), new LineTo(x + w, y + h * .50),
                new LineTo(x + w, y + h * .64),
                new CubicCurveTo(x + w, y + h * .84, x + w * .78, y + h, x + w * .50, y + h),
                new CubicCurveTo(x + w * .22, y + h, x, y + h * .84, x, y + h * .64),
                new LineTo(x, y + h * .50), new ClosePath());
        mitad.setFill(Color.web("#20A997"));
        mitad.setClip(new Rectangle(x, y, w, h));
        Rectangle borde = new Rectangle(x, y, w, h);
        borde.setArcWidth(w); borde.setArcHeight(w);
        borde.setFill(Color.TRANSPARENT); borde.setStroke(Color.web("#123148"));
        borde.setStrokeWidth(size * .045);
        Line separador = new Line(x, y + h * .50, x + w, y + h * .50);
        separador.setStroke(Color.web("#123148")); separador.setStrokeWidth(size * .035);
        capsula.getChildren().addAll(cuerpo, mitad, separador, borde);
        capsula.getTransforms().add(new Rotate(-38, size / 2, size / 2));
        Circle insignia = new Circle(size * .15, Color.web("#123148"));
        insignia.setCenterX(size * .82); insignia.setCenterY(size * .18);
        Rectangle masV = new Rectangle(size * .035, size * .17, Color.WHITE);
        masV.setX(size * .8025); masV.setY(size * .095);
        Rectangle masH = new Rectangle(size * .17, size * .035, Color.WHITE);
        masH.setX(size * .735); masH.setY(size * .1625);
        dibujo.getChildren().addAll(fondo, capsula, insignia, masV, masH);
        return envolver(size, dibujo);
    }

    private static Pane lienzo(double size) {
        Pane pane = new Pane();
        pane.setMinSize(size, size); pane.setPrefSize(size, size); pane.setMaxSize(size, size);
        return pane;
    }

    private static StackPane envolver(double size, Node dibujo) {
        StackPane marca = new StackPane(dibujo);
        marca.setMinSize(size, size); marca.setPrefSize(size, size); marca.setMaxSize(size, size);
        marca.setAlignment(Pos.CENTER);
        return marca;
    }
}
