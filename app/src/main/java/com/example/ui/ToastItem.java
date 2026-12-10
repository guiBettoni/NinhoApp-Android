package com.example.ui;

public final class ToastItem {
    public final String id;
    public final String message;
    public final ToastTone tone;
    public final Runnable onUndo;

    public ToastItem(String id, String message, ToastTone tone, Runnable onUndo) {
        this.id = id;
        this.message = message;
        this.tone = tone;
        this.onUndo = onUndo;
    }
}
