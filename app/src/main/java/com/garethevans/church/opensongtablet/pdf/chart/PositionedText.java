package com.garethevans.church.opensongtablet.pdf.chart;

/**
 * A glyph or word with page coordinates. Units are arbitrary as long as they are
 * consistent within a page (PDF points or OCR pixels).
 */
public class PositionedText {
    public final String text;
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    public final float fontSize;
    public final int page;

    public PositionedText(String text, float x, float y, float width, float height, float fontSize, int page) {
        this.text = text == null ? "" : text;
        this.x = x;
        this.y = y;
        this.width = Math.max(width, 0f);
        this.height = Math.max(height, 0f);
        this.fontSize = fontSize > 0f ? fontSize : Math.max(height, 1f);
        this.page = page;
    }

    public float right() {
        return x + width;
    }

    public boolean isBlank() {
        return text.trim().isEmpty();
    }
}
