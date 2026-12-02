package com.nyayatrack.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Small line icons drawn with JavaFX SVGPath on a 24 x 24 grid, so no image files or icon library are needed.
 * The colour and line width come from the .icon rule in style.css.
 */
public final class Icons {

    private static final Map<String, String> PATHS = new HashMap<>();

    static {
        PATHS.put("scale", "M16 16 L19 8 L22 16 C21.13 16.65 20.08 17 19 17 C17.92 17 16.87 16.65 16 16 Z "
                + "M2 16 L5 8 L8 16 C7.13 16.65 6.08 17 5 17 C3.92 17 2.87 16.65 2 16 Z "
                + "M7 21 H17 M12 3 V21 M3 7 H5 C7 7 10 6 12 5 C14 6 17 7 19 7 H21");
        PATHS.put("dashboard", rect(3, 3, 7, 9, 1.5) + rect(14, 3, 7, 5, 1.5) + rect(14, 12, 7, 9, 1.5)
                + rect(3, 16, 7, 5, 1.5));
        PATHS.put("folder", "M4 20 H20 A2 2 0 0 0 22 18 V8 A2 2 0 0 0 20 6 H12.07 A2 2 0 0 1 10.41 5.1 "
                + "L9.59 3.9 A2 2 0 0 0 7.93 3 H4 A2 2 0 0 0 2 5 V18 A2 2 0 0 0 4 20 Z");
        PATHS.put("calendar", rect(3, 4, 18, 18, 2) + "M16 2 V6 M8 2 V6 M3 10 H21");
        PATHS.put("calendarPlus", "M21 13 V6 A2 2 0 0 0 19 4 H5 A2 2 0 0 0 3 6 V20 A2 2 0 0 0 5 22 H13 "
                + "M16 2 V6 M8 2 V6 M3 10 H21 M19 16 V22 M16 19 H22");
        PATHS.put("users", "M16 21 V19 A4 4 0 0 0 12 15 H6 A4 4 0 0 0 2 19 V21 " + circle(9, 7, 4)
                + "M22 21 V19 A4 4 0 0 0 19 15.13 M16 3.13 A4 4 0 0 1 16 10.88");
        PATHS.put("user", circle(12, 8, 4) + "M4 21 A8 8 0 0 1 20 21");
        PATHS.put("chart", "M3 3 V21 H21 M8 17 V10 M13 17 V6 M18 17 V13");
        PATHS.put("landmark", "M3 21 H21 M5 21 V11 M19 21 V11 M9.5 21 V11 M14.5 21 V11 M2 11 L12 4 L22 11 Z");
        PATHS.put("gavel", "M14.5 12.5 L6.5 20.5 A2.12 2.12 0 0 1 3.5 17.5 L11.5 9.5 "
                + "M16 16 L22 10 M8 8 L14 2 M9 7 L17 15 M21 11 L13 3");
        PATHS.put("briefcase", rect(2, 7, 20, 14, 2) + "M16 21 V5 A2 2 0 0 0 14 3 H10 A2 2 0 0 0 8 5 V21");
        PATHS.put("plus", "M12 5 V19 M5 12 H19");
        PATHS.put("search", circle(11, 11, 7) + "M21 21 L16.7 16.7");
        PATHS.put("download", "M21 15 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V15 M7 10 L12 15 L17 10 M12 15 V3");
        PATHS.put("play", "M7 4 V20 L20 12 Z");
        PATHS.put("code", "M16 18 L22 12 L16 6 M8 6 L2 12 L8 18");
        PATHS.put("moon", "M12 3 A6 6 0 0 0 21 12 A9 9 0 1 1 12 3 Z");
        PATHS.put("sun", circle(12, 12, 4) + "M12 2 V4 M12 20 V22 M4.93 4.93 L6.34 6.34 M17.66 17.66 L19.07 19.07 "
                + "M2 12 H4 M20 12 H22 M6.34 17.66 L4.93 19.07 M19.07 4.93 L17.66 6.34");
        PATHS.put("check", "M20 6 L9 17 L4 12");
        PATHS.put("checkCircle", circle(12, 12, 9) + "M8.5 12 L11 14.5 L15.5 9.5");
        PATHS.put("x", "M18 6 L6 18 M6 6 L18 18");
        PATHS.put("arrowUpRight", "M7 17 L17 7 M8 7 H17 V16");
        PATHS.put("chevronLeft", "M15 18 L9 12 L15 6");
        PATHS.put("chevronRight", "M9 18 L15 12 L9 6");
        PATHS.put("alert", "M21.73 18 L13.73 4 A2 2 0 0 0 10.25 4 L2.25 18 A2 2 0 0 0 4 21 H20 A2 2 0 0 0 21.73 18 Z "
                + "M12 9 V13 M12 17 H12.01");
        PATHS.put("clock", circle(12, 12, 9) + "M12 7 V12 L15 14");
        PATHS.put("hourglass", "M5 22 H19 M5 2 H19 M17 22 V17.83 A2 2 0 0 0 16.41 16.41 L12 12 L7.59 16.41 "
                + "A2 2 0 0 0 7 17.83 V22 M7 2 V6.17 A2 2 0 0 0 7.59 7.59 L12 12 L16.41 7.59 A2 2 0 0 0 17 6.17 V2");
        PATHS.put("activity", "M22 12 H18 L15 21 L9 3 L6 12 H2");
        PATHS.put("info", circle(12, 12, 9) + "M12 16 V12 M12 8 H12.01");
        PATHS.put("refresh", "M21 12 A9 9 0 1 1 18.36 5.64 L21 8 M21 3 V8 H16");
        PATHS.put("terminal", "M4 17 L10 11 L4 5 M12 19 H20");
    }

    private Icons() {
    }

    /** An icon of the given size in pixels, e.g. Icons.icon("plus", 16). */
    public static Node icon(String name, double size) {
        SVGPath path = new SVGPath();
        path.setContent(PATHS.getOrDefault(name, ""));
        path.getStyleClass().add("icon");
        path.setScaleX(size / 24);
        path.setScaleY(size / 24);

        StackPane box = new StackPane(new Group(path)); // the Group makes the scaled size count for layout
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.setMouseTransparent(true);
        return box;
    }

    // SVGPath only understands paths, so circles and rounded rectangles are written as paths

    private static String circle(double cx, double cy, double r) {
        return String.format(Locale.ROOT, "M%s %s A%s %s 0 1 0 %s %s A%s %s 0 1 0 %s %s Z ",
                cx - r, cy, r, r, cx + r, cy, r, r, cx - r, cy);
    }

    private static String rect(double x, double y, double w, double h, double r) {
        return String.format(Locale.ROOT, "M%s %s H%s A%s %s 0 0 1 %s %s V%s A%s %s 0 0 1 %s %s H%s "
                        + "A%s %s 0 0 1 %s %s V%s A%s %s 0 0 1 %s %s Z ",
                x + r, y, x + w - r, r, r, x + w, y + r, y + h - r, r, r, x + w - r, y + h, x + r,
                r, r, x, y + h - r, y + r, r, r, x + r, y);
    }
}
