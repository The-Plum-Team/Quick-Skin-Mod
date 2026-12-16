package com.quickskin.mod.client.gui.panel;

/** Shared drawing and hit geometry in scaled GUI pixels. */
record WardrobeLayout(int left, int top, int grid, int columns, int rows, int page, int count) {
    static WardrobeLayout at(int right, int center, int width, int height, int count, int page, boolean selected) {
        int columns = count > 4 ? 4 : 1;
        int rows = columns == 1 ? 4 : Math.min(5, (count + 3) / 4);
        int size = 8 + 23 * columns + (selected ? 32 : 0);
        int left = Math.max(2, Math.min(right + 7, width - size - 2));
        if (left < right && right - 24 - size - 7 >= 2) left = right - 24 - size - 7;
        int top = Math.max(2, Math.min(center - 68, height - 138));
        return new WardrobeLayout(left, top, left + (selected ? 32 : 0), columns, rows, page, count);
    }

    int width() { return 8 + 23 * columns; }
    int height() { return 6 + 23 * rows + (columns == 1 ? 0 : 15); }
    int y() { return top + (136 - height()) / 2; }
    int x(int i) { return grid + 15 + i % columns * 23; }
    int center(int i) { return y() + 14 + i / columns * 23; }
    int pages() { return (count + 19) / 20; }
    int first() { return page * 20; }
    int itemY(int row) { return top + 24 + row * 22; }

    int footerTop() { return center((rows - 1) * columns) + 11; }
    int footerTextY(int lineHeight) {
        int bottom = y() + height() - 2; // Inside the frame.
        return footerTop() + (bottom - footerTop() - lineHeight) / 2;
    }

    int previousX() { return grid + 63; }
    int nextX() { return grid + width() - 8; }
    int titleWidth() { return pages() > 1 ? previousX() - grid - 9 : width() - 8; }
    int titleX() { return grid + 4 + titleWidth() / 2; }

    boolean list(double x, double y) {
        return left != grid && x >= left && x < left + 26 && y >= top && y < top + 136;
    }

    boolean slots(double x, double y) {
        return x >= grid && x < grid + width() && y >= y() && y < y() + height();
    }

    int hit(double x, double y) {
        for (int i = 0; i < columns * rows && i + first() < count; i++) {
            if (Math.abs(x - x(i)) <= 11 && Math.abs(y - center(i)) <= 11) return first() + i;
        }
        return -1;
    }
}
