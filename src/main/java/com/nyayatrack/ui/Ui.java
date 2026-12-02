package com.nyayatrack.ui;

import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.model.QueryResult;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** Small helpers shared by all screens: text styles, cards, status pills, tables and messages. */
public final class Ui {

    /** Tables grow to show every row (the page scrolls, not the table). These are their row sizes in pixels. */
    private static final double ROW_HEIGHT = 48;
    private static final double HEADER_HEIGHT = 46;

    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.US);

    private Ui() {
    }

    // ------------------------------------------------------------------ text

    /** A label with one style class from style.css. */
    public static Label text(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    public static Label pageTitle(String text) {
        return text(text, "page-title");
    }

    public static Label sectionTitle(String text) {
        return text(text, "section-title");
    }

    public static Label cardTitle(String text) {
        return text(text, "card-title");
    }

    /** Small spaced-out capitals, e.g. "JUDICIAL CASE REGISTRY". */
    public static Label eyebrow(String text) {
        return text(spaced(text), "eyebrow");
    }

    /**
     * JavaFX CSS has no letter-spacing, so a thin space (U+2009) is put between the letters instead.
     * "Case type" becomes "C A S E   T Y P E" with narrow gaps.
     */
    public static String spaced(String text) {
        StringBuilder out = new StringBuilder();
        for (char ch : text.toUpperCase(Locale.ROOT).toCharArray()) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(ch == ' ' ? "  " : String.valueOf(ch));
        }
        return out.toString();
    }

    /** The thin line under every page title. */
    public static Region rule() {
        Region line = new Region();
        line.getStyleClass().add("rule");
        line.setMaxWidth(Double.MAX_VALUE);
        return line;
    }

    /** An empty region that takes all spare width in an HBox, pushing the next nodes to the right. */
    public static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /** A dark rounded box with a thin gold top edge. */
    public static VBox card(Node... children) {
        VBox card = new VBox(16, children);
        card.getStyleClass().add("card");
        return card;
    }

    /** A form field: bold caption above the input. */
    public static VBox field(String caption, Node input) {
        if (input instanceof Region region) {
            region.setMaxWidth(Double.MAX_VALUE);
        }
        return new VBox(6, text(caption, "field-label"), input);
    }

    /** A rounded status badge. The colour comes from the text: "Pending" gets the .pill-pending rule, etc. */
    public static Label pill(String text) {
        Label pill = text(text, "pill");
        pill.getStyleClass().add("pill-" + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-"));
        pill.setMinWidth(Region.USE_PREF_SIZE);
        return pill;
    }

    // ------------------------------------------------------------------ buttons and links

    public static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setMnemonicParsing(false);
        button.setOnAction(e -> action.run());
        return button;
    }

    /** Outlined button for the less important action next to a main button. */
    public static Button secondaryButton(String text, Runnable action) {
        Button button = button(text, action);
        button.getStyleClass().add("secondary");
        return button;
    }

    public static Hyperlink link(String text, Runnable action) {
        Hyperlink link = new Hyperlink(text);
        link.setMnemonicParsing(false);
        link.setOnAction(e -> {
            link.setVisited(false);
            action.run();
        });
        return link;
    }

    /** A link with a small "go there" arrow after the text, e.g. "Open case register ↗". */
    public static Hyperlink arrowLink(String text, Runnable action) {
        Hyperlink link = link(text, action);
        link.setGraphic(Icons.icon("arrowUpRight", 14));
        link.setContentDisplay(ContentDisplay.RIGHT);
        link.setGraphicTextGap(6);
        return link;
    }

    // ------------------------------------------------------------------ numbers

    /** 1867 -> "1,867". */
    public static String number(long value) {
        return NUMBERS.format(value);
    }

    /** plural(1, "case") -> "1 case", plural(3, "case") -> "3 cases". */
    public static String plural(long count, String word) {
        return number(count) + " " + (count == 1 ? word : word + "s");
    }

    /** Numbers from QueryResult arrive as text; empty or invalid text counts as 0. */
    public static double parseNumber(String text) {
        try {
            return Double.parseDouble(text.trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ tables

    /** A table column that shows whatever the function returns for each row, as text. */
    public static <T> TableColumn<T, String> column(String title, Function<T, Object> value) {
        TableColumn<T, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> {
            Object v = value.apply(cell.getValue());
            return new SimpleStringProperty(v == null ? "" : v.toString());
        });
        return col;
    }

    /** A table column that shows a node (a status pill, a link...) built from each row. */
    public static <T> TableColumn<T, T> nodeColumn(String title, Function<T, Node> render) {
        TableColumn<T, T> col = new TableColumn<>(title);
        col.setSortable(false);
        col.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty || item == null ? null : render.apply(item));
            }
        });
        return col;
    }

    /** Makes the table exactly as tall as its rows, and keeps it that way when the rows change. */
    public static void autoHeight(TableView<?> table) {
        table.setFixedCellSize(ROW_HEIGHT);
        InvalidationListener resize = o -> {
            int rows = table.getItems() == null ? 0 : table.getItems().size();
            double height = HEADER_HEIGHT + Math.max(rows, 2) * ROW_HEIGHT + 2;
            table.setMinHeight(height);
            table.setPrefHeight(height);
            table.setMaxHeight(height);
        };
        table.itemsProperty().addListener((o, oldItems, newItems) -> {
            if (oldItems != null) {
                oldItems.removeListener(resize);
            }
            if (newItems != null) {
                newItems.addListener(resize);
            }
            resize.invalidated(null);
        });
        if (table.getItems() != null) {
            table.getItems().addListener(resize);
        }
        resize.invalidated(null);
    }

    /** Fills a table with any QueryResult: one column per SQL column, sized to fit its text. */
    public static void fillTable(TableView<List<String>> table, QueryResult result) {
        table.getColumns().clear();
        for (int i = 0; i < result.columns().size(); i++) {
            final int index = i;
            String title = prettify(result.columns().get(i));
            TableColumn<List<String>, String> col = column(title, row -> row.get(index));
            int longest = title.length();
            for (List<String> row : result.rows()) {
                longest = Math.max(longest, row.get(i).length());
            }
            col.setPrefWidth(Math.min(450, longest * 8 + 32)); // about 8 pixels per character
            table.getColumns().add(col);
        }
        table.setItems(FXCollections.observableArrayList(result.rows()));
    }

    /** SQL column name to a readable header: "TOTAL_DELAY_DAYS" -> "Total delay days". */
    public static String prettify(String sqlName) {
        String words = sqlName.replace('_', ' ').toLowerCase(Locale.ROOT).trim();
        return words.isEmpty() ? sqlName : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    // ------------------------------------------------------------------ messages

    /** A short confirmation in the bottom-right corner. */
    public static void info(String message) {
        Dialogs.toast(message, false);
    }

    /** Every screen calls this when something goes wrong, so errors look the same everywhere. */
    public static void error(Exception e) {
        String title = e instanceof InvalidCaseException ? "Please check the input" : "Database error";
        Dialogs.toast(title + ": " + (e.getMessage() == null ? e.toString() : e.getMessage()), true);
    }
}
