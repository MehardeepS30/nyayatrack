package com.nyayatrack.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

import java.util.List;

/** The two chart shapes used by the dashboard and analytics pages, drawn with plain JavaFX nodes. */
public final class Charts {

    /** One coloured part of the ring chart, e.g. ("Pending", 3, "#c99a3c"). */
    public record Slice(String label, long value, String color) {
    }

    private Charts() {
    }

    /** A ring split into coloured parts with the total in the middle (the dashboard's "Case status" chart). */
    public static StackPane donut(List<Slice> slices, double size, double thickness) {
        double center = size / 2;
        double radius = (size - thickness) / 2;
        long total = slices.stream().mapToLong(Slice::value).sum();

        Pane ring = new Pane();
        ring.setMinSize(size, size);
        ring.setMaxSize(size, size);
        if (total == 0) {
            ring.getChildren().add(arc(center, radius, 90, -360, "#3a3135", thickness));
        } else {
            double start = 90; // 12 o'clock
            for (Slice slice : slices) {
                if (slice.value() == 0) {
                    continue;
                }
                double length = 360.0 * slice.value() / total;
                Arc part = arc(center, radius, start, -length, slice.color(), thickness); // negative = clockwise
                Tooltip.install(part, new Tooltip(slice.label() + ": " + slice.value()));
                ring.getChildren().add(part);
                start -= length;
            }
        }

        StackPane chart = new StackPane(ring, Ui.text(Ui.number(total), "donut-total"));
        chart.setMinSize(size, size);
        chart.setMaxSize(size, size);
        return chart;
    }

    private static Arc arc(double center, double radius, double start, double length, String color, double width) {
        Arc arc = new Arc(center, center, radius, radius, start, length);
        arc.setType(ArcType.OPEN);
        arc.setFill(null);
        arc.setStroke(Color.web(color));
        arc.setStrokeWidth(width);
        arc.setStrokeLineCap(StrokeLineCap.BUTT);
        return arc;
    }

    /**
     * A name and value on one line with a bar underneath.
     *
     * @param fraction how full the bar is, from 0 to 1 (value divided by the largest value)
     * @param height   bar thickness in pixels
     */
    public static VBox bar(String name, String value, double fraction, double height) {
        Label nameLabel = Ui.text(name, "bar-name");
        HBox top = new HBox(12, nameLabel, Ui.spacer(), Ui.text(value, "bar-value"));

        Region track = new Region();
        track.getStyleClass().add("bar-track");
        Region fill = new Region();
        fill.getStyleClass().add("bar-fill");
        for (Region r : List.of(track, fill)) {
            r.setMinHeight(height);
            r.setPrefHeight(height);
            r.setMaxHeight(height);
        }
        track.setMaxWidth(Double.MAX_VALUE);

        // the StackPane stretches both regions; the fill is capped at a share of the full width
        StackPane line = new StackPane(track, fill);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        fill.maxWidthProperty().bind(line.widthProperty().multiply(Math.max(0, Math.min(1, fraction))));

        return new VBox(7, top, line);
    }
}
