package io.github.micaui.core;

/** A half-open rectangle in logical GUI pixels. */
public record Rect(int x, int y, int width, int height) {
    public Rect {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Negative rectangle size");
        }
    }

    public int right() {
        return x + width;
    }

    public int bottom() {
        return y + height;
    }

    public boolean contains(double px, double py) {
        return px >= x && py >= y && px < right() && py < bottom();
    }

    public boolean contains(Rect other) {
        return other.x >= x && other.y >= y && other.right() <= right() && other.bottom() <= bottom();
    }

    public boolean overlaps(Rect other) {
        return width > 0 && height > 0 && other.width > 0 && other.height > 0
                && x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom();
    }

    Rect intersection(Rect other) {
        int left = Math.max(x, other.x);
        int top = Math.max(y, other.y);
        return new Rect(left, top, Math.max(0, Math.min(right(), other.right()) - left),
                Math.max(0, Math.min(bottom(), other.bottom()) - top));
    }

    Rect inset(int padding) {
        return new Rect(x + Math.min(width, padding), y + Math.min(height, padding),
                (int) Math.max(0, width - 2L * padding), (int) Math.max(0, height - 2L * padding));
    }
}
