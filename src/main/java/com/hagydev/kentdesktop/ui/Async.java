package com.hagydev.kentdesktop.ui;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/*
 * Ejecuta trabajo bloqueante (HTTP) fuera del hilo de JavaFX y devuelve
 * el resultado o el error al hilo de UI.
 */
public final class Async {

    /* Hilos daemon: no impiden que la JVM termine al cerrar la ventana */
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "kent-worker");
        thread.setDaemon(true);
        return thread;
    });

    private Async() {}

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        EXECUTOR.execute(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Throwable e) {
                Platform.runLater(() -> onError.accept(e));
            }
        });
    }
}
