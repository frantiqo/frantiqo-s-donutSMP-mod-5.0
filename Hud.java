
package dh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.*;
import static dh.Core.*;

class Hud {
    record Line(String s, int color) {}
    record Bounds(int x, int y, int width, int height) {}

    static int color(String hex, int alpha) {
        try {
            return (alpha << 24)
                    | (Integer.parseInt(hex.replace("#", ""), 16) & 0xFFFFFF);
        } catch (Exception e) {
            return (alpha << 24) | 0x22D3EE;
        }
    }

    static int luminance(int c) {
        return ((c >> 16 & 255) * 299 + (c >> 8 & 255) * 587 + (c & 255) * 114) / 1000;
    }

    static int mix(int a, int b, float k) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= (int) ((a >> shift & 255) * (1 - k) + (b >> shift & 255) * k) << shift;
        }
        return out;
    }

    /** písmo na tmavém pozadí nesmí být tmavé, stín ho jinak rozmaže */
    static int bright(int c) {
        for (int i = 0; i < 8 && luminance(c) < 130; i++) c = mix(c, 0xFFFFFFFF, 0.3f);
        return c;
    }

    static int background(int a) {
        int c = color(cfg.bg, 255);
        for (int i = 0; i < 8 && luminance(c) > 60; i++) c = mix(c, 0xFF000000, 0.35f);
        return alpha(c, a);
    }

    static int accent() {
        return bright(color(cfg.accent, 255));
    }

    static int text() {
        return bright(color(cfg.text, 255));
    }

    static String signed(double v) {
        return (v < 0 ? "-" : "+") + fmt(Math.abs(v));
    }

    static int sign(double v) {
        return bright(color(v < 0 ? cfg.minus : cfg.plus, 255));
    }

    static float scale() {
        return Math.max(50, Math.min(200, cfg.hudScale)) / 100f;
    }

    static boolean preview;

    static int alpha(int color, int a) { return (color & 0xFFFFFF) | (a << 24); }

    /** bílý nebo tmavý text podle pozadí, aby byl vždy čitelný */
    static int readable(int bg) {
        int r = bg >> 16 & 255, gr = bg >> 8 & 255, b = bg & 255;
        return r * 299 + gr * 587 + b * 114 > 140_000 ? 0xFF0B1224 : 0xFFFFFFFF;
    }

    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int c) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            g.fill(x + in, y + i, x + w - in, y + i + 1, c);
            g.fill(x + in, y + h - i - 1, x + w - in, y + h - i, c);
        }
        g.fill(x, y + r, x + w, y + h - r, c);
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, cfg.opacity);
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int opacity) {
        int a = Math.max(20, Math.min(100, opacity)) * 255 / 100;
        round(g, x, y, w, h, 7, background(a));
        g.fill(x + 7, y, x + w - 7, y + 2, accent());
    }

    static int contentWidth(List<Line> lines) {
        var font = Minecraft.getInstance().font;
        int w = 120;

        for (Line line : lines) {
            w = Math.max(w, font.width(line.s()) + 16);
        }

        return w;
    }

    static int contentHeight(List<Line> lines) {
        return lines.isEmpty() ? 0 : lines.size() * 11 + 9;
    }

    static Bounds bounds(int x, int y, List<Line> lines) {
        if (lines.isEmpty()) return new Bounds(x, y, 0, 0);

        float scale = scale();

        return new Bounds(
                x,
                y,
                (int) Math.ceil(contentWidth(lines) * scale),
                (int) Math.ceil(contentHeight(lines) * scale)
        );
    }

    static boolean contains(Bounds b, double x, double y) {
        return b.width() > 0
                && x >= b.x()
                && x <= b.x() + b.width()
                && y >= b.y()
                && y <= b.y() + b.height();
    }

    static void block(GuiGraphicsExtractor g,
                      int x, int y, List<Line> lines) {
        if (lines.isEmpty()) return;

        var font = Minecraft.getInstance().font;
        float scale = scale();

        int w = contentWidth(lines);
        int h = contentHeight(lines);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);

        panel(g, 0, 0, w, h);

        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            g.text(font, line.s(), 8, 6 + i * 11, line.color());
        }

        g.pose().popMatrix();
    }

    static List<Line> mainLines() {
        List<Line> lines = new ArrayList<>();
        double daily = cfg.nowMoney - cfg.startMoney;

        if (cfg.showBalance) {
            lines.add(new Line(cfg.balanceKnown ? "Balance: " + fmt(cfg.nowMoney) : "Balance: type /bal", text()));
        }
        if (cfg.showToday && cfg.balanceKnown) {
            lines.add(new Line("Today: " + signed(daily), sign(daily)));
        }
        return lines;
    }

    static List<Line> noteLines() {
        return cfg.note.isBlank() ? List.of() : List.of(new Line(cfg.note, text()));
    }

    static Bounds noteBounds() {
        return bounds(cfg.noteX, cfg.noteY, noteLines());
    }

    static List<Line> profitLines() {
        if (!cfg.showProfit) return List.of();

        return List.of(
                new Line("PROFIT", accent()),
                new Line("Total: " + signed(cfg.profit), sign(cfg.profit)),
                new Line(cfg.profitRunning ? "Tracking: ON" : "Tracking: PAUSED",
                        text())
        );
    }

    static List<Line> eventLines(long now) {
        List<Line> lines = new ArrayList<>();

        if (raffleOpen) {
            lines.add(new Line("FREE GIVEAWAY", accent()));
            lines.add(new Line("Type " + cfg.keyword + " to join", text()));

            lines.add(new Line(
                    "Joined: " + entrants.size()
                            + (raffleEnd > 0
                            ? " | " + Math.max(0,
                            (raffleEnd - now + 999) / 1000) + "s"
                            : ""),
                    text()
            ));

            entrants.stream().limit(5)
                    .forEach(n -> lines.add(new Line("  " + n, text())));
        }

        if (now < auctionEnd + 15_000 && auctionEnd > 0) {
            boolean live = now < auctionEnd;

            lines.add(new Line((live ? "AUCTION " + (auctionEnd - now + 999) / 1000 + "s: "
                    : topBidder.isEmpty() ? "ENDED: " : "SOLD: ") + auctionItem, accent()));
            lines.add(new Line("Value: " + (auctionValue > 0 ? fmt(auctionValue) : "unknown"), text()));

            var best = topBids();
            if (best.isEmpty()) lines.add(new Line("No bids yet", text()));
            for (int i = 0; i < best.size(); i++) {
                lines.add(new Line((i + 1) + ". " + best.get(i).getKey() + ": " + fmt(best.get(i).getValue()),
                        i == 0 ? sign(1) : text()));
            }
            if (live) lines.add(new Line("Payments to you count as bids", text()));
        }

        if (lines.isEmpty() && preview) {
            lines.add(new Line("EVENTS", accent()));
            lines.add(new Line("Giveaway / auction shows here", text()));
        }
        return lines;
    }

    static Bounds mainBounds() {
        return bounds(cfg.hudX, cfg.hudY, mainLines());
    }

    static Bounds profitBounds() {
        return bounds(cfg.profitX, cfg.profitY, profitLines());
    }

    static Bounds eventBounds() {
        return bounds(cfg.eventX, cfg.eventY, eventLines(System.currentTimeMillis()));
    }

    static void draw(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();

        if (cfg.hud) {
            block(g, cfg.hudX, cfg.hudY, mainLines());
            block(g, cfg.profitX, cfg.profitY, profitLines());
            block(g, cfg.noteX, cfg.noteY, noteLines());
        }

        if (cfg.showEvents) {
            block(g, cfg.eventX, cfg.eventY, eventLines(now));

            // ikona draženého itemu nad panelem
            var icon = Menu.icons == null ? null : Menu.icons.get(auctionId);
            if (icon != null && now < auctionEnd + 15_000) {
                panel(g, cfg.eventX, cfg.eventY - 24, 22, 22);
                g.item(icon, cfg.eventX + 3, cfg.eventY - 21);
            }
        }

        var font = Minecraft.getInstance().font;

        if (now < popupUntil) {
            int w = font.width(popupText) + 24;
            int x = (g.guiWidth() - w) / 2;
            panel(g, x, 30, w, 24, 100);
            g.text(font, popupText, x + 12, 39, text());
        }

        long t = now - celebrateAt;
        if (t < 4500) fireworks(g, t);
    }

    static void fireworks(GuiGraphicsExtractor g, long t) {
        int[] colors = {0xFFFF5C8A, 0xFFFFD84D, 0xFF4ADE80, 0xFF38BDF8, 0xFFC084FC, 0xFFFF9F43};
        int sw = g.guiWidth(), sh = g.guiHeight();

        for (int burst = 0; burst < 7; burst++) {
            float age = (t - burst * 350) / 1100f;
            if (age < 0 || age > 1) continue;
            int cx = sw * (1 + (burst * 5) % 7) / 8;
            int cy = sh / 6 + (burst * 37) % (sh / 3);
            float radius = 70 * (1 - (1 - age) * (1 - age));
            int size = age < 0.6f ? 3 : 2;

            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI / 20;
                float r = radius * (i % 2 == 0 ? 1f : 0.6f);
                int x = cx + (int) (Math.cos(angle) * r);
                int y = cy + (int) (Math.sin(angle) * r + 30 * age * age);
                g.fill(x, y, x + size, y + size,
                        alpha(colors[(burst + i % 2) % colors.length], (int) (255 * (1 - age * age))));
            }
        }

        var font = Minecraft.getInstance().font;
        int w = font.width(celebrateText) + 20;
        float scale = 1.5f + Math.max(0, 1 - t / 300f);

        g.pose().pushMatrix();
        g.pose().translate(sw / 2f, sh / 4f);
        g.pose().scale(scale, scale);
        panel(g, -w / 2, -11, w, 24, 100);
        g.text(font, celebrateText, -w / 2 + 10, -3, 0xFFFFD84D);
        g.pose().popMatrix();
    }
}
