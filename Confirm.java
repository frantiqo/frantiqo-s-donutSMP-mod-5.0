

package dh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

class Confirm extends Screen {
    private final String question;
    private final String heading;
    private final String yesLabel;
    private final Runnable yes;

    Confirm(String question, Runnable yes) {
        this(question, "PAYMENT PROTECTION", "SEND", yes);
    }

    Confirm(String question, String heading, String yesLabel, Runnable yes) {
        super(Component.literal("Confirm"));
        this.question = question;
        this.heading = heading;
        this.yesLabel = yesLabel;
        this.yes = yes;
    }

    static void box(GuiGraphicsExtractor g, int cx, int cy, String q) {
        boxAt(g, cx, cy - 55, q, "BUY PROTECTION", "BUY");
    }

    static void boxAt(GuiGraphicsExtractor g,
                      int cx,
                      int top,
                      String q,
                      String heading,
                      String yesLabel) {
        var font = Minecraft.getInstance().font;

        int w = Math.max(
                340,
                Math.max(font.width(q), font.width(heading)) + 44
        );

        int left = cx - w / 2;
        int bottom = top + 90;

        Hud.round(g, left - 2, top - 2, w + 4, bottom - top + 4, 9, 0xFFFF4D5E);
        Hud.round(g, left, top, w, bottom - top, 8, 0xFF1A0A10);

        g.text(
                font,
                heading,
                cx - font.width(heading) / 2,
                top + 10,
                0xFFFF3B3B
        );

        g.text(
                font,
                q,
                cx - font.width(q) / 2,
                top + 36,
                0xFFFFFFFF
        );

        Hud.round(g, cx - 90, top + 62, 80, 20, 6, 0xFFDC2626);
        Hud.round(g, cx + 10, top + 62, 80, 20, 6, 0xFF475569);

        g.text(
                font,
                yesLabel,
                cx - 50 - font.width(yesLabel) / 2,
                top + 68,
                -1
        );

        g.text(
                font,
                "CANCEL",
                cx + 50 - font.width("CANCEL") / 2,
                top + 68,
                -1
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g,
                                   int mx, int my, float delta) {
        boxAt(
                g,
                width / 2,
                height / 2 - 55,
                question,
                heading,
                yesLabel
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        int cx = width / 2;
        int top = height / 2 - 55;

        if (e.y() >= top + 62 && e.y() < top + 82) {
            boolean ok = e.x() >= cx - 90 && e.x() < cx - 10;
            boolean cancel = e.x() >= cx + 10 && e.x() < cx + 90;

            if (ok || cancel) {
                Minecraft.getInstance().gui.setScreen(null);

                if (ok) {
                    yes.run();
                }
            }
        }

        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
