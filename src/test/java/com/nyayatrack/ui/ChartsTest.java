package com.nyayatrack.ui;

import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Arc;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChartsTest {

    /** Each arc as "start/length/colour", e.g. "90.0/-135.0/0xc99a3cff". */
    private static List<String> arcs(StackPane donut) {
        return Find.all(donut, Arc.class, a -> true).stream()
                .map(a -> a.getStartAngle() + "/" + a.getLength() + "/" + a.getStroke())
                .toList();
    }

    // breaks if parts are not proportional to their values, go the wrong way round,
    // or do not start where the previous part ended
    @Test
    void donutSplitsTheRingInProportionClockwiseFromTwelveOClock() {
        List<String> arcs = Fx.call(() -> arcs(Charts.donut(List.of(
                new Charts.Slice("Pending", 3, "#c99a3c"),
                new Charts.Slice("Active", 2, "#2f8f7d"),
                new Charts.Slice("Closed", 3, "#8d9db6")), 140, 16)));
        // 3/8 of 360 = 135, 2/8 of 360 = 90
        assertEquals(List.of(
                "90.0/-135.0/0xc99a3cff",
                "-45.0/-90.0/0x2f8f7dff",
                "-135.0/-135.0/0x8d9db6ff"), arcs);
    }

    // breaks if a status with no cases draws an empty part or shifts the others
    @Test
    void donutSkipsPartsWithNoCases() {
        List<String> arcs = Fx.call(() -> arcs(Charts.donut(List.of(
                new Charts.Slice("Pending", 3, "#c99a3c"),
                new Charts.Slice("Active", 0, "#2f8f7d"),
                new Charts.Slice("Closed", 1, "#8d9db6")), 140, 16)));
        assertEquals(List.of("90.0/-270.0/0xc99a3cff", "-180.0/-90.0/0x8d9db6ff"), arcs);
    }

    // breaks if an empty registry divides by zero instead of drawing a plain grey ring
    @Test
    void donutWithNoCasesDrawsOneGreyRingAndShowsZero() {
        List<String> arcs = Fx.call(() -> arcs(Charts.donut(List.of(
                new Charts.Slice("Pending", 0, "#c99a3c")), 140, 16)));
        String total = Fx.call(() -> Find.texts(Charts.donut(List.of(
                new Charts.Slice("Pending", 0, "#c99a3c")), 140, 16), "donut-total").get(0));
        assertEquals(List.of("90.0/-360.0/0x3a3135ff"), arcs);
        assertEquals("0", total);
    }

    // breaks if the donut's centre stops showing the total of all parts
    @Test
    void donutShowsTheTotalInTheMiddle() {
        String total = Fx.call(() -> Find.texts(Charts.donut(List.of(
                new Charts.Slice("Pending", 3, "#c99a3c"),
                new Charts.Slice("Active", 2, "#2f8f7d"),
                new Charts.Slice("Closed", 3, "#8d9db6")), 140, 16), "donut-total").get(0));
        assertEquals("8", total);
    }

    /** Lays a bar out 400 px wide and returns the width of its coloured fill. */
    private static double fillWidth(double fraction) {
        return Fx.call(() -> {
            VBox bar = Charts.bar("Lawyer absent", "3", fraction, 4);
            StackPane box = new StackPane(bar);
            box.resize(400, 100);
            box.layout();
            box.layout();
            return Find.one(bar, Region.class, r -> r.getStyleClass().contains("bar-fill")).getWidth();
        });
    }

    // breaks if the fill ignores its fraction (e.g. every bar drawn full, or a zero value showing a bar)
    @Test
    void barFillCoversItsFractionOfTheWidth() {
        assertEquals(100.0, fillWidth(0.25), 0.5);
        assertEquals(0.0, fillWidth(0), 0.5);
    }

    // breaks if the bar stops showing its name and value
    @Test
    void barShowsItsNameAndValue() {
        List<String> texts = Fx.call(() -> {
            VBox bar = Charts.bar("Lawyer absent", "3", 1, 4);
            return List.of(Find.texts(bar, "bar-name").get(0), Find.texts(bar, "bar-value").get(0));
        });
        assertEquals(List.of("Lawyer absent", "3"), texts);
    }
}
