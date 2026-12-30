package com.lumina.twinstar.client.graph;

import com.lumina.bridge.screen.Brush;
import com.lumina.twinstar.graph.NodeKind;

/** The colours of the pattern graph and the few shapes it is made of. */
final class GraphPaint {
    static final int BACK = 0xFF16171A, PANEL = 0xFF1F2125, CARD = 0xFF282B31, CARD_HOT = 0xFF343841, CARD_MIDDLE = 0xFF303641, FIELD = 0xFF1A1C20,
            GROUP = 0xFF21252E, LINE = 0xFF3B3F48, GROUP_LINE = 0xFF4C5F82, TEXT = 0xFFEEF0F3, DIM = 0xFFA9AEB9, ACCENT = 0xFF6EA8FE,
            ON_ACCENT = 0xFF0C1626, ORANGE = 0xFFF2A65A, DOT = 0xFF2B2E35;
    /** Told apart by lightness as well as by hue. */
    static final int[] WIRES = {0xFF6EA8FE, 0xFFF2A65A, 0xFFC3A0FF, 0xFFF2D64B, 0xFF5FD3D9, 0xFFFF9EC7, 0xFFE4E7EC, 0xFF8D94A3};

    private GraphPaint() {
    }

    static int color(NodeKind.Category category) {
        return switch (category) {
            case CONDITION -> 0xFF6EA8FE;
            case LIMIT -> 0xFFF2D64B;
            case ACTION -> 0xFFF2A65A;
            case MACHINE -> 0xFFC3A0FF;
            case OTHER -> 0xFFB9BEC9;
        };
    }

    /** A filled box with round corners, drawn in steps of a quarter unit. */
    static void round(Brush g, int x, int y, int w, int h, int radius, int color) {
        g.to(x, y, 0.25);
        int r = Math.min(radius, Math.min(w, h) / 2) * 4, W = w * 4, H = h * 4;
        for (int i = 0, next; i < r; i = next) {
            int in = inset(r, i);
            next = i + 1;
            while (next < r && inset(r, next) == in)
                next++;         // rows of one width are one box
            box(g, in, i, W - in, next, color);
            box(g, in, H - next, W - in, H - i, color);
        }
        box(g, 0, r, W, H - r, color);
        g.back();
    }

    private static int inset(int r, int row) {
        return r - (int) Math.round(Math.sqrt(r * r - (r - row - 0.5) * (r - row - 0.5)));
    }

    static void framed(Brush g, int x, int y, int w, int h, int radius, int color, int line) {
        round(g, x - 1, y - 1, w + 2, h + 2, radius + 1, line);
        round(g, x, y, w, h, radius, color);
    }

    static void diamond(Brush g, int cx, int cy, int size, int color) {
        g.to(cx, cy, 0.25);
        int s = size * 4;
        for (int i = -s; i < s; i++) {
            int half = s - Math.abs(i);
            box(g, -half, i, half, i + 1, color);
        }
        g.back();
    }

    static void box(Brush g, int left, int top, int right, int bottom, int color) {
        g.fill(left, top, right - left, bottom - top, color);
    }

    /** Down, right or up along straight pieces, with an arrow head at the end; {@code points}: x, y, x, y … */
    static void wire(Brush g, int color, boolean dashed, int... points) {
        for (int i = 0; i + 3 < points.length; i += 2) {
            int x1 = Math.min(points[i], points[i + 2]), x2 = Math.max(points[i], points[i + 2]);
            int y1 = Math.min(points[i + 1], points[i + 3]), y2 = Math.max(points[i + 1], points[i + 3]);
            boolean flat = y1 == y2;
            int length = flat ? x2 - x1 : y2 - y1;
            for (int d = 0; d <= length; d += dashed ? 5 : length + 1) {
                int to = Math.min(length, dashed ? d + 2 : length);
                if (flat)
                    box(g, x1 + d, y1, x1 + to + 1, y1 + 1, color);
                else
                    box(g, x1, y1 + d, x1 + 1, y1 + to + 1, color);
            }
        }
        int n = points.length;
        int x = points[n - 2], y = points[n - 1], dx = Integer.signum(x - points[n - 4]), dy = Integer.signum(y - points[n - 3]);
        for (int i = 0; i < 4; i++) {
            if (dx != 0)
                box(g, x - dx * i, y - i, x - dx * i + 1, y + i + 1, color);
            else
                box(g, x - i, y - dy * i, x + i + 1, y - dy * i + 1, color);
        }
    }
}
