package com.nyayatrack.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * The pop-up form ("modal") and the short messages in the bottom-right corner ("toasts").
 * Both are drawn inside the main window, on two layers that App puts above the pages,
 * so they match the theme instead of opening plain system dialog windows.
 */
public final class Dialogs {

    /** What a form does when its main button is clicked. Throwing an exception keeps the form open. */
    @FunctionalInterface
    public interface FormAction {
        void run() throws Exception;
    }

    private static StackPane modalLayer;
    private static VBox toastLayer;

    private Dialogs() {
    }

    /** Called once by App.start(): adds the two layers above the pages. */
    public static void install(StackPane root) {
        modalLayer = new StackPane();
        modalLayer.getStyleClass().add("modal-backdrop");
        modalLayer.setPadding(new Insets(30));
        modalLayer.setVisible(false);

        toastLayer = new VBox(10);
        toastLayer.setAlignment(Pos.BOTTOM_RIGHT);
        toastLayer.setPadding(new Insets(24));
        toastLayer.setPickOnBounds(false); // clicks on its empty area reach the page underneath

        root.getChildren().addAll(modalLayer, toastLayer);
        root.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE && modalLayer.isVisible()) {
                close();
                e.consume();
            }
        });
    }

    /**
     * Shows a form. When the main button is clicked, action.run() does the work:
     * if it throws (e.g. InvalidCaseException from CaseService), the message appears inside the form
     * and the form stays open with everything the user typed.
     */
    public static void form(String eyebrow, String title, Node content, String actionText, FormAction action) {
        Label error = Ui.text("", "form-error");
        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        showError(error, null);

        Button cancel = Ui.secondaryButton("Cancel", Dialogs::close);
        Button save = Ui.button(actionText, () -> {
        });
        save.setDefaultButton(true);
        save.setOnAction(e -> {
            try {
                action.run();
                close();
            } catch (Exception ex) {
                showError(error, ex.getMessage() == null ? ex.toString() : ex.getMessage());
            }
        });

        VBox box = new VBox(22,
                new VBox(8, Ui.eyebrow(eyebrow), Ui.text(title, "modal-title")),
                content,
                error,
                new HBox(10, Ui.spacer(), cancel, save));
        box.getStyleClass().add("modal");
        box.setMaxWidth(780);
        box.setMaxHeight(Region.USE_PREF_SIZE);

        modalLayer.getChildren().setAll(box);
        modalLayer.setVisible(true);
        FadeTransition fade = new FadeTransition(Duration.millis(160), modalLayer);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    private static void showError(Label error, String message) {
        error.setText(message);
        error.setVisible(message != null);
        error.setManaged(message != null);
    }

    public static void close() {
        modalLayer.setVisible(false);
        modalLayer.getChildren().clear();
    }

    /** A message that fades out by itself (errors stay longer). Click it to dismiss it early. */
    public static void toast(String message, boolean isError) {
        if (toastLayer == null) { // only if called before App.start() installed the layers
            new Alert(isError ? Alert.AlertType.ERROR : Alert.AlertType.INFORMATION, message).showAndWait();
            return;
        }
        Label text = new Label(message);
        text.setWrapText(true);
        text.setMaxWidth(400);

        HBox toast = new HBox(12, Icons.icon(isError ? "alert" : "checkCircle", 18), text);
        toast.getStyleClass().add("toast");
        if (isError) {
            toast.getStyleClass().add("toast-error");
        }
        toast.setAlignment(Pos.CENTER_LEFT);
        toast.setMaxWidth(Region.USE_PREF_SIZE);
        toast.setOnMouseClicked(e -> toastLayer.getChildren().remove(toast));
        toastLayer.getChildren().add(toast);

        FadeTransition in = new FadeTransition(Duration.millis(180), toast);
        in.setFromValue(0);
        in.setToValue(1);
        FadeTransition out = new FadeTransition(Duration.millis(400), toast);
        out.setToValue(0);
        SequentialTransition life = new SequentialTransition(
                in, new PauseTransition(Duration.seconds(isError ? 7 : 3.5)), out);
        life.setOnFinished(e -> toastLayer.getChildren().remove(toast));
        life.play();
    }
}
