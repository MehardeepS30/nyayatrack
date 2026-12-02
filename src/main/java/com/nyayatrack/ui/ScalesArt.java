package com.nyayatrack.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Shape;

/**
 * The scales of justice on the dashboard, drawn as thin gold lines with JavaFX shapes (no image file).
 * Coordinates are on a 620 x 400 canvas. The beam is tilted: the left pan rides higher than the right.
 */
public final class ScalesArt {

    private static final Color LINE = Color.web("#d8a680");

    private ScalesArt() {
    }

    public static Node create() {
        Group art = new Group();

        // base: flat rings getting smaller towards the top
        for (int i = 0; i < 5; i++) {
            art.getChildren().add(line(new Ellipse(310, 356, 70 - i * 11, 16 - i * 2.6), 1.3));
        }
        // pillar: three thin lines
        for (double x : new double[] {305, 310, 315}) {
            art.getChildren().add(line(new Line(x, 84, x, 350), 1.2));
        }
        // pivot on top of the pillar
        art.getChildren().add(line(new Polygon(310, 48, 298, 82, 322, 82), 1.4));
        art.getChildren().add(line(new Line(310, 48, 310, 82), 1));
        // beam: a long thin wedge from the high left end to the low right end
        art.getChildren().add(line(new Polygon(128, 36, 310, 72, 500, 116, 500, 121, 310, 85, 128, 41), 1.4));

        pan(art, 128, 39, 200);
        pan(art, 500, 119, 284);

        art.setEffect(new DropShadow(22, Color.web("#d8a680", 0.35))); // soft golden glow

        StackPane box = new StackPane(art);
        box.setMinSize(620, 400);
        box.setPrefSize(620, 400);
        box.setMaxSize(620, 400);
        return box;
    }

    /** One pan hanging from (x, hangY): two strings, a rim and a wire-frame bowl underneath. */
    private static void pan(Group art, double x, double hangY, double rimY) {
        double rx = 78;
        double ry = 17;
        double depth = 44;
        art.getChildren().addAll(
                line(new Line(x, hangY, x - rx, rimY), 1.2),
                line(new Line(x, hangY, x + rx, rimY), 1.2),
                faint(new Line(x, hangY, x + rx * 0.3, rimY - ry * 0.95)),
                line(new Ellipse(x, rimY, rx, ry), 1.4),
                line(bowl(x, rimY, rx, depth), 1.4));
        // vertical wires of the bowl, meeting at the bottom
        for (double k : new double[] {0.3, 0.6, 0.85}) {
            art.getChildren().add(faint(bowl(x, rimY, rx * k, depth)));
        }
        // horizontal wires: smaller rings lower in the bowl
        for (double t : new double[] {0.35, 0.7}) {
            double s = Math.sqrt(1 - t * t);
            art.getChildren().add(faint(new Ellipse(x, rimY + depth * t, rx * s, ry * s)));
        }
    }

    /** The lower half of an ellipse: from 9 o'clock down through 6 o'clock to 3 o'clock. */
    private static Arc bowl(double x, double y, double rx, double depth) {
        Arc arc = new Arc(x, y, rx, depth, 180, 180);
        arc.setType(ArcType.OPEN);
        return arc;
    }

    private static Shape line(Shape shape, double width) {
        shape.setFill(null);
        shape.setStroke(LINE);
        shape.setStrokeWidth(width);
        return shape;
    }

    private static Shape faint(Shape shape) {
        line(shape, 0.9);
        shape.setOpacity(0.55);
        return shape;
    }
}
