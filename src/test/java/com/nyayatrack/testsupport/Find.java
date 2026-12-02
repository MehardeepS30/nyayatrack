package com.nyayatrack.testsupport;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

/** Finds nodes on a screen the way a user would: by their text, caption or style. Call on the FX thread. */
public final class Find {

    private Find() {
    }

    /** Every node under root (root included) of the given type that matches the test, in screen order. */
    public static <T extends Node> List<T> all(Node root, Class<T> type, Predicate<T> test) {
        List<T> found = new ArrayList<>();
        collect(root, type, test, found);
        return found;
    }

    private static <T extends Node> void collect(Node node, Class<T> type, Predicate<T> test, List<T> found) {
        if (node == null || !node.isVisible()) {
            return;
        }
        if (type.isInstance(node) && test.test(type.cast(node))) {
            found.add(type.cast(node));
        }
        if (node instanceof ScrollPane scroll) {
            collect(scroll.getContent(), type, test, found);
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, type, test, found);
            }
        }
    }

    public static <T extends Node> T one(Node root, Class<T> type, Predicate<T> test) {
        List<T> found = all(root, type, test);
        if (found.isEmpty()) {
            throw new NoSuchElementException("No " + type.getSimpleName() + " matches on screen");
        }
        return found.get(0);
    }

    /** The button or link showing exactly this text. */
    public static ButtonBase button(Node root, String text) {
        return one(root, ButtonBase.class, b -> text.equals(b.getText()));
    }

    /** True if a visible label or button shows exactly this text. */
    public static boolean hasText(Node root, String text) {
        return !all(root, Labeled.class, l -> text.equals(l.getText())).isEmpty();
    }

    /** Texts of the visible labels that have this style class, in screen order. */
    public static List<String> texts(Node root, String styleClass) {
        return all(root, Label.class, l -> l.getStyleClass().contains(styleClass)).stream()
                .map(Label::getText).toList();
    }

    /** The input under a form caption made by Ui.field, e.g. field(root, "Case number"). */
    @SuppressWarnings("unchecked")
    public static <T extends Node> T field(Node root, String caption) {
        VBox field = one(root, VBox.class, box -> box.getChildren().size() == 2
                && box.getChildren().get(0) instanceof Label label
                && label.getStyleClass().contains("field-label")
                && caption.equals(label.getText()));
        return (T) field.getChildren().get(1);
    }

    /** Texts of the toast messages currently in the bottom-right corner. */
    public static List<String> toasts(Node root) {
        return all(root, Parent.class, p -> p.getStyleClass().contains("toast")).stream()
                .map(toast -> one(toast, Label.class, l -> true).getText()).toList();
    }

    /** The visible pop-up form, or null if none is open. */
    public static Parent modal(Node root) {
        List<Parent> modals = all(root, Parent.class, p -> p.getStyleClass().contains("modal"));
        return modals.isEmpty() ? null : modals.get(0);
    }

    /** The buttons (not links) with this text, e.g. to tell a page button from a form button. */
    public static List<Button> buttons(Node root, String text) {
        return all(root, Button.class, b -> text.equals(b.getText()));
    }
}
