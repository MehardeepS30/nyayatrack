package com.nyayatrack.testsupport;

import com.nyayatrack.ui.Dialogs;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Runs test code on the JavaFX thread, like the real app does. */
public final class Fx {

    @FunctionalInterface
    public interface Action<T> {
        T run() throws Exception;
    }

    @FunctionalInterface
    public interface VoidAction {
        void run() throws Exception;
    }

    private static boolean started;

    private Fx() {
    }

    private static synchronized void start() throws InterruptedException {
        if (started) {
            return;
        }
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(ready::countDown);
        Platform.setImplicitExit(false); // keep the toolkit alive between test classes
        ready.await(30, TimeUnit.SECONDS);
        started = true;
    }

    /** Runs the action on the JavaFX thread, waits for it and returns its result (or rethrows its error). */
    public static <T> T call(Action<T> action) {
        try {
            start();
            CompletableFuture<T> result = new CompletableFuture<>();
            Platform.runLater(() -> {
                try {
                    result.complete(action.run());
                } catch (Throwable t) {
                    result.completeExceptionally(t);
                }
            });
            return result.get(60, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException r) {
                throw r;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new RuntimeException(cause);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void run(VoidAction action) {
        call(() -> {
            action.run();
            return null;
        });
    }

    /**
     * Puts a page in a scene with the app's stylesheet and the pop-up/toast layers, and lays it out,
     * so controls build their insides (table cells etc.) as they would on screen. Call on the FX thread.
     */
    public static StackPane mount(Node page) {
        StackPane holder = new StackPane(page);
        Dialogs.install(holder);
        Scene scene = new Scene(holder, 1500, 1000);
        scene.getStylesheets().add(Fx.class.getResource("/style.css").toExternalForm());
        layout(holder);
        return holder;
    }

    /** Re-applies CSS and layout, e.g. after a refresh added new nodes. Call on the FX thread. */
    public static void layout(StackPane holder) {
        holder.applyCss();
        holder.resize(1500, Math.max(1000, holder.prefHeight(1500)));
        holder.layout();
        holder.applyCss();
        holder.layout();
    }

    /** A left mouse click, for nodes that react to clicks rather than to an action (rows, labels). */
    public static void click(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, true, null));
    }
}
