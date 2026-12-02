package com.nyayatrack.ui;

import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.testsupport.Find;
import com.nyayatrack.testsupport.Fx;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogsTest {

    /** The text of the visible error box inside the open form, or null when it is hidden. */
    private static String formError(StackPane holder) {
        List<Label> errors = Find.all(Find.modal(holder), Label.class, l -> l.getStyleClass().contains("form-error"));
        return errors.isEmpty() ? null : errors.get(0).getText();
    }

    // breaks if a failed save closes the form (losing what was typed) or hides the reason
    @Test
    void failedSaveKeepsTheFormOpenAndShowsWhy() {
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Dialogs.form("Case registry", "Register a new case", new Label("fields"), "Register case", () -> {
                throw new InvalidCaseException("Choose a case type.");
            });
            assertNull(formError(holder), "no error before the first click");
            Find.buttons(Find.modal(holder), "Register case").get(0).fire();
            assertNotNull(Find.modal(holder), "form should stay open");
            assertEquals("Choose a case type.", formError(holder));
        });
    }

    // breaks if a successful save leaves the form on screen, or runs the save twice
    @Test
    void successfulSaveRunsTheActionOnceAndClosesTheForm() {
        AtomicInteger runs = new AtomicInteger();
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Dialogs.form("Case registry", "Register a new case", new Label("fields"), "Register case",
                    runs::incrementAndGet);
            Find.buttons(Find.modal(holder), "Register case").get(0).fire();
            assertNull(Find.modal(holder), "form should close");
        });
        assertEquals(1, runs.get());
    }

    // breaks if Cancel does nothing or saves anyway
    @Test
    void cancelClosesTheFormWithoutSaving() {
        AtomicInteger runs = new AtomicInteger();
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Dialogs.form("x", "Register a new case", new Label("fields"), "Register case", runs::incrementAndGet);
            Find.buttons(Find.modal(holder), "Cancel").get(0).fire();
            assertNull(Find.modal(holder));
        });
        assertEquals(0, runs.get());
    }

    // breaks if the Escape key no longer closes the form
    @Test
    void escapeKeyClosesTheForm() {
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Dialogs.form("x", "Register a new case", new Label("fields"), "Register case", () -> {
            });
            holder.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
            assertNull(Find.modal(holder));
        });
    }

    // breaks if errors and confirmations look the same (errors get the red .toast-error style)
    @Test
    void errorToastsAreMarkedAsErrorsAndConfirmationsAreNot() {
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Dialogs.toast("Hearing scheduled.", false);
            Dialogs.toast("Database error: ORA-00942", true);
            List<Parent> toasts = Find.all(holder, Parent.class, p -> p.getStyleClass().contains("toast"));
            assertEquals(2, toasts.size());
            assertTrue(!toasts.get(0).getStyleClass().contains("toast-error"));
            assertTrue(toasts.get(1).getStyleClass().contains("toast-error"));
            assertEquals(List.of("Hearing scheduled.", "Database error: ORA-00942"), Find.toasts(holder));
        });
    }

    // breaks if input mistakes are reported as database failures or the other way round
    @Test
    void uiErrorTellsInputMistakesApartFromDatabaseFailures() {
        Fx.run(() -> {
            StackPane holder = Fx.mount(new StackPane());
            Ui.error(new InvalidCaseException("Choose the hearing date."));
            Ui.error(new SQLException("ORA-12541: no listener"));
            List<String> toasts = Find.toasts(holder);
            assertTrue(toasts.get(0).contains("check the input") && toasts.get(0).contains("Choose the hearing date."),
                    toasts.get(0));
            assertTrue(toasts.get(1).contains("Database error") && toasts.get(1).contains("ORA-12541"),
                    toasts.get(1));
        });
    }
}
