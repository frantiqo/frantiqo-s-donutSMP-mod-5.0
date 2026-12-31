
package dh;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;

import static dh.Core.*;
import static dh.Hud.*;

class Menu extends Screen {
    // {index záložky, název}; index -1 = nadpis kategorie
    static final Object[][] NAV = {
            {-1, "SETUP"}, {6, "HUD"}, {7, "Settings"},
            {-1, ""}, {10, "Profit"}, {11, "Balance"}, {8, "Buy protect"}, {9, "Pay protect"}, {13, "Purchases"},
            {-1, "MONEY MAKING"}, {0, "Crafting"}, {1, "Smelting"}, {3, "My orders"},
            {-1, "STREAMING"}, {4, "Giveaway"}, {5, "Auction"}
    };

    static final String[] TIMES = {"1h", "1d", "3d", "1w", "1mo"};
    static final long[] MS = {3_600_000L, 86_400_000L, 259_200_000L, 604_800_000L, 2_592_000_000L};
    static final String[] SWATCHES = {"38BDF8", "A855F7", "F472B6", "FB7185", "FBBF24", "4ADE80", "F8FAFC", "0B1224"};

    static final int W = 456;
    static final int H = 264;
    static boolean bySpeed;
    private KeyMapping waiting;
    private int slider = -1;

    static int tab;
    static int time = 1;

    static String winner = "";
    static String search = "";
    static String picked = "";
    static String qty = "64";
    static String each = "";

    static Map<String, ItemStack> icons;

    private record Zone(int x, int y, int w, int h, Runnable run) {}

    private final List<Zone> zones = new ArrayList<>();

    private volatile List<String[]> rows = List.of();
    private volatile String status = "";

    private int scroll;
    private int left;
    private int top;

    private final long opened = System.currentTimeMillis();

    // 0 = nic, 1 = hlavní HUD, 2 = event panel, 3 = profit panel
    private int dragTarget;
    private int dragOffsetX;
    private int dragOffsetY;

    Menu() {
        super(Component.literal("frantiqo's DonutSMP Mod"));
    }

    @Override
    public void extractBackground(
            GuiGraphicsExtractor g,
            int mx,
            int my,
            float delta
    ) {
        if (!cfg.seeThrough) {
            g.fill(0, 0, width, height, 0xA0050814);
        }
    }

    static Map<String, ItemStack> icons() {
        if (icons == null) {
            icons = new TreeMap<>();

            for (var item : BuiltInRegistries.ITEM) {
                if (item != Items.AIR) {
                    icons.put(
                            BuiltInRegistries.ITEM.getKey(item).getPath(),
                            new ItemStack(item)
                    );
                }
            }
        }

        return icons;
    }

    static String name(String id) {
        var stack = icons().get(id);
        return stack == null ? id : stack.getHoverName().getString();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;

        dragTarget = 0;

        int x = left + 108;

        if (tab < 2) {
            box(
                    x + 190,
                    top + 30,
                    150,
                    "Search...",
                    search,
                    v -> {
                        search = v;
                        scroll = 0;
                    }
            );
        }

        if (tab == 3) {
            box(x, top + 30, 130, "Find item...", search, v -> {
                search = v;
                scroll = 0;
            });

            box(x + 140, top + 30, 50, "Count", qty, v -> qty = v);
            box(x + 200, top + 30, 70, "Price each", each, v -> each = v);
        }

        if (tab == 4) {
            row(0, "Twitch channel", cfg.twitch, v -> cfg.twitch = v);

            row(1, "Join word", cfg.keyword, v -> {
                if (!v.isBlank()) cfg.keyword = v;
            });

            box(
                    x + 230,
                    top + 8,
                    100,
                    "Duration sec",
                    "" + cfg.raffleSeconds,
                    v -> cfg.raffleSeconds = Math.max(
                            10,
                            Math.min(3600, (int) num(v, cfg.raffleSeconds))
                    )
            );
        }

        if (tab == 5) {
            box(x, top + 8, 130, "Find item...", search, v -> { search = v; scroll = 0; });
            box(x + 140, top + 8, 60, "Seconds", "" + cfg.auctionSeconds,
                    v -> cfg.auctionSeconds = Math.max(5, Math.min(600, (int) num(v, cfg.auctionSeconds))));
            box(x + 210, top + 8, 130, "Worth (optional)", cfg.auctionWorth, v -> cfg.auctionWorth = v);
        }

        if (tab == 6) {
            box(x + 74, top + 8, 60, "Accent", cfg.accent, v -> cfg.accent = v);
            box(x + 74, top + 28, 60, "Background", cfg.bg, v -> cfg.bg = v);
            box(x + 74, top + 48, 60, "Text", cfg.text, v -> cfg.text = v);
            box(x + 74, top + 68, 60, "Profit", cfg.plus, v -> cfg.plus = v);
            box(x + 74, top + 88, 60, "Loss", cfg.minus, v -> cfg.minus = v);
            box(x + 74, top + 170, 266, "Your own text on screen", cfg.note, v -> cfg.note = v);
        }

        if (tab == 7) {
            box(x + 100, top + 30, 240, "Paste API key", "", v -> { if (!v.isBlank()) cfg.apiKey = v.trim(); });
            box(x + 100, top + 52, 240, "Paste orders key", "", v -> { if (!v.isBlank()) cfg.ordersKey = v.trim(); });
            box(x + 100, top + 74, 240, "e.g. dirt, cobblestone", cfg.ignore, v -> cfg.ignore = v);
        }

        if (tab == 8) {
            box(x + 130, top + 40, 120, "Warn from price", fmt(cfg.buyLimit), v -> cfg.buyLimit = num(v, cfg.buyLimit));
        }

        if (tab == 9) {
            box(x + 130, top + 40, 120, "Payment limit", fmt(cfg.payLimit), v -> cfg.payLimit = num(v, cfg.payLimit));
            box(x + 130, top + 130, 120, "Celebrate from", fmt(cfg.popupLimit), v -> cfg.popupLimit = num(v, cfg.popupLimit));
        }

        if (tab == 10) {
            box(x + 130, top + 232, 120, "Edit profit", fmt(cfg.profit), v -> {
                boolean negative = v.trim().startsWith("-");
                double value = parse(negative ? v.trim().substring(1) : v);
                if (value >= 0) editProfit(negative ? -value : value);
            });
        }

        load();
    }

    private static double num(String s, double old) {
        double value = parse(s);
        return value < 0 ? old : value;
    }

    private void box(
            int x,
            int y,
            int w,
            String hint,
            String value,
            Consumer<String> set
    ) {
        EditBox b = new EditBox(
                font,
                x,
                y,
                w,
                16,
                Component.literal(hint)
        );

        b.setMaxLength(200);
        b.setHint(Component.literal(hint));
        b.setValue(value);

        b.setResponder(v -> {
            set.accept(v);
            save();
        });

        addRenderableWidget(b);
    }

    private void row(
            int i,
            String label,
            String value,
            Consumer<String> set
    ) {
        box(
                left + 190,
                top + 30 + i * 22,
                130,
                label,
                value,
                set
        );
    }

    private void load() {
        rows = List.of();
        status = "";

        int currentTab = tab;
        long window = MS[Math.max(0, Math.min(time, MS.length - 1))];

        if (currentTab >= 2) return;

        status = "Calculating...";

        pool.execute(() -> {
            try {
                rows = market.rank(
                        currentTab == 1 ? "smelt" : "craft",
                        window,
                        bySpeed
                );

                status = rows.isEmpty()
                        ? (cfg.apiKey.isBlank()
                        ? "Add your API key in Settings"
                        : "Not enough data yet")
                        : "";

            } catch (Exception e) {
                status = "Error: " + e.getMessage();
            }
        });
    }

    private void button(
            GuiGraphicsExtractor g,
            int x,
            int y,
            int w,
            String label,
            boolean on,
            int mx,
            int my,
            Runnable run
    ) {
        boolean hover = mx >= x
                && mx < x + w
                && my >= y
                && my < y + 16;

        int back = on ? mix(accent(), 0xFF000000, 0.55f) : hover ? 0xFF334A7D : 0xFF172A4D;
        round(g, x, y, w, 14, 5, back);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 3, 0xFFFFFFFF);

        zones.add(new Zone(x, y, w, 14, run));
    }

    private void open(int t) {
        waiting = null;
        Hud.preview = false;
        tab = t;
        scroll = 0;
        search = "";
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor g,
            int mx,
            int my,
            float delta
    ) {
        zones.clear();
        follow(mx, my);

        float animation = Math.min(
                1f,
                (System.currentTimeMillis() - opened) / 180f
        );

        int slide = (int) (
                (1 - animation) * (1 - animation) * 24
        );

        panel(g, left, top + slide, W, H, cfg.menuOpacity);
        round(g, left + 3, top + slide + 4, 98, H - 8, 6, 0x66000000);
        g.text(font, "frantiqo's", left + 10, top + 9 + slide, accent());
        g.text(font, "DonutSMP Mod", left + 10, top + 19 + slide, 0xFFFFFFFF);

        int navY = top + 31;
        for (Object[] item : NAV) {
            int index = (int) item[0];
            if (index < 0) {
                g.text(font, (String) item[1], left + 10, navY + 2, 0xFF94A3B8);
                navY += ((String) item[1]).isEmpty() ? 5 : 11;
            } else {
                button(g, left + 8, navY, 88, (String) item[1], tab == index, mx, my, () -> open(index));
                navY += 15;
            }
        }

        int x = left + 108;

        if (tab < 2) {
            for (int i = 0; i < TIMES.length; i++) {
                int index = i;

                button(
                        g,
                        x + i * 42,
                        top + 8,
                        38,
                        TIMES[i],
                        time == i,
                        mx,
                        my,
                        () -> {
                            time = index;
                            load();
                        }
                );
            }

            long age = lastScan == 0
                    ? -1
                    : (System.currentTimeMillis() - lastScan) / 1000;

            button(
                    g,
                    x,
                    top + 30,
                    80,
                    "Refresh now",
                    false,
                    mx,
                    my,
                    () -> {
                        pool.execute(market::scan);
                        load();
                    }
            );

            if (tab == 0) {
                button(g, x + 220, top + 8, 120, bySpeed ? "Sort: per hour" : "Sort: per item",
                        false, mx, my, () -> { bySpeed = !bySpeed; load(); });
            }

            g.text(
                    font,
                    status.isEmpty()
                            ? "Updated " + (age < 0 ? "never" : age + "s ago")
                            : status,
                    x,
                    top + 52,
                    0xFF94A3B8
            );

            list(
                    g,
                    rows.stream()
                            .filter(r -> r[0].toLowerCase(Locale.ROOT)
                                    .contains(search.toLowerCase(Locale.ROOT)
                                            .replace(' ', '_')))
                            .toList(),
                    64,
                    mx,
                    my,
                    null
            );

        } else if (tab == 3) {
            button(
                    g,
                    x + 280,
                    top + 30,
                    56,
                    "Add",
                    false,
                    mx,
                    my,
                    () -> {
                        double count = parse(qty);
                        double price = parse(each);

                        if (picked.isEmpty() || count < 1 || price <= 0) {
                            popup("Pick an item, count and price");
                            return;
                        }

                        cfg.buys.add(
                                new Buy(name(picked), (int) count, price)
                        );

                        save();
                    }
            );

            g.text(
                    font,
                    picked.isEmpty()
                            ? "Pick an item:"
                            : "Selected: " + name(picked),
                    x,
                    top + 52,
                    text()
            );

            pick(g, 64, 3, mx, my);

            g.text(font, "Added orders show up under Purchases.", x, top + 130, 0xFFCBD5E1);

        } else if (tab == 4) {
            g.text(font, "Twitch channel", x, top + 34, text());
            g.text(font, "Join word", x, top + 56, text());

            button(
                    g,
                    x,
                    top + 80,
                    100,
                    raffleOpen ? "Close" : "Open free",
                    raffleOpen,
                    mx,
                    my,
                    () -> {
                        raffleOpen = !raffleOpen;

                        if (raffleOpen) {
                            entrants.clear();
                            winner = "";

                            raffleEnd = System.currentTimeMillis()
                                    + cfg.raffleSeconds * 1000L;

                            twitch();
                        } else {
                            raffleEnd = 0;
                        }

                        save();
                    }
            );

            button(
                    g,
                    x + 110,
                    top + 80,
                    80,
                    "Draw winner",
                    false,
                    mx,
                    my,
                    Core::finishRaffle
            );

            button(
                    g,
                    x + 200,
                    top + 80,
                    50,
                    "Clear",
                    false,
                    mx,
                    my,
                    () -> {
                        entrants.clear();
                        winner = "";
                        raffleOpen = false;
                        raffleEnd = 0;
                        save();
                    }
            );

            String remaining = raffleOpen
                    ? "   " + Math.max(
                    0,
                    (raffleEnd - System.currentTimeMillis() + 999) / 1000
            ) + "s left"
                    : "";

            g.text(
                    font,
                    "Entries: " + entrants.size()
                            + remaining
                            + "   Winner: "
                            + (winner.isEmpty() ? "—" : winner),
                    x,
                    top + 104,
                    text()
            );

            list(
                    g,
                    entrants.stream()
                            .map(n -> new String[]{n, "", ""})
                            .toList(),
                    118,
                    mx,
                    my,
                    null
            );

        } else if (tab == 5) {
            pick(g, 30, 8, mx, my);

            round(g, x, top + 198, 340, 30, 6, 0xFF172A4D);
            if (picked.isEmpty()) {
                g.text(font, "Click an item above to auction it", x + 10, top + 209, 0xFFFFFFFF);
            } else {
                g.item(icons().get(picked), x + 8, top + 205);
                Double market1 = market.price(picked, MS[1]);
                double typed = parse(cfg.auctionWorth);
                String worth = typed >= 0 && !cfg.auctionWorth.isBlank() ? fmt(typed)
                        : market1 != null ? fmt(market1) : "unknown";
                g.text(font, name(picked), x + 32, top + 202, 0xFFFFFFFF);
                g.text(font, "Worth: " + worth, x + 32, top + 214, accent());
            }

            button(g, x, top + 238, 150, "Start " + cfg.auctionSeconds + "s auction", false, mx, my, () -> {
                if (picked.isEmpty()) {
                    popup("Pick an item first");
                    return;
                }
                auctionItem = name(picked);
                auctionId = picked;
                topBidder = "";
                topBid = 0;
                bids.clear();
                double manual = parse(cfg.auctionWorth);
                if (!cfg.auctionWorth.isBlank() && manual >= 0) {
                    auctionValue = manual;
                } else {
                    Double value = market.price(picked, MS[1]);
                    auctionValue = value == null ? 0 : value;
                }
                auctionEnd = System.currentTimeMillis() + cfg.auctionSeconds * 1000L;
                twitch();
            });

            button(g, x + 158, top + 238, 80, "End now", false, mx, my, () -> {
                if (System.currentTimeMillis() < auctionEnd) auctionEnd = System.currentTimeMillis();
            });
            button(g, x + 246, top + 238, 80, "Cancel", false, mx, my, () -> {
                auctionEnd = 0;
                bids.clear();
                topBid = 0;
                topBidder = "";
            });
            var best = topBids();
            for (int i = 0; i < best.size(); i++) {
                g.text(font, (i + 1) + ". " + best.get(i).getKey() + " " + fmt(best.get(i).getValue()),
                        x + 195, top + 199 + i * 10, i == 0 ? sign(1) : text());
            }

        } else if (tab == 6) {
            String[] labels = {"Accent", "Background", "Text", "Profit", "Loss"};
            String[] current = {cfg.accent, cfg.bg, cfg.text, cfg.plus, cfg.minus};
            for (int i = 0; i < labels.length; i++) {
                int row = i, y = top + 9 + i * 20;
                g.text(font, labels[i], x, y + 3, 0xFFFFFFFF);
                round(g, x + 140, y, 14, 14, 4, 0xFFFFFFFF);
                round(g, x + 141, y + 1, 12, 12, 3, color(current[i], 255));
                for (int j = 0; j < SWATCHES.length; j++) {
                    int sx = x + 164 + j * 22;
                    String hex = SWATCHES[j];
                    round(g, sx, y, 18, 14, 5, 0xFF64748B);
                    round(g, sx + 1, y + 1, 16, 12, 4, color(hex, 255));
                    zones.add(new Zone(sx, y, 18, 14, () -> {
                        if (row == 0) cfg.accent = hex;
                        else if (row == 1) cfg.bg = hex;
                        else if (row == 2) cfg.text = hex;
                        else if (row == 3) cfg.plus = hex;
                        else cfg.minus = hex;
                        save();
                        rebuildWidgets();
                    }));
                }
            }

            slider(g, 0, "HUD opacity", cfg.opacity, 20, 100);
            slider(g, 1, "Menu opacity", cfg.menuOpacity, 20, 100);
            slider(g, 2, "HUD size", cfg.hudScale, 50, 200);

            toggle(g, 0, "Balance", cfg.showBalance, mx, my, () -> cfg.showBalance = !cfg.showBalance);
            toggle(g, 1, "Today", cfg.showToday, mx, my, () -> cfg.showToday = !cfg.showToday);
            toggle(g, 2, "Profit", cfg.showProfit, mx, my, () -> cfg.showProfit = !cfg.showProfit);
            toggle(g, 3, "Events", cfg.showEvents, mx, my, () -> cfg.showEvents = !cfg.showEvents);
            toggle(g, 4, "Whole HUD", cfg.hud, mx, my, () -> cfg.hud = !cfg.hud);
            toggle(g, 5, "See-through", cfg.seeThrough, mx, my, () -> cfg.seeThrough = !cfg.seeThrough);

            g.text(font, "Left-drag any HUD panel to move it", x, top + 236, 0xFFCBD5E1);

            Hud.preview = true;
            Hud.draw(g);

        } else if (tab == 7) {
            g.text(font, "API key " + (cfg.apiKey.isBlank() ? "(none)" : "(saved)"), x, top + 34, 0xFFFFFFFF);
            g.text(font, "Orders " + (cfg.ordersKey.isBlank() ? "(none)" : "(saved)"), x, top + 56, 0xFFFFFFFF);
            g.text(font, "Ignored items", x, top + 78, 0xFFFFFFFF);
            g.text(font, "Ignored items are hidden from rankings.", x, top + 98, 0xFFCBD5E1);

            g.text(font, "Keybinds", x, top + 122, accent());
            bind(g, menuKey, "Open menu", top + 136, mx, my);
            bind(g, hudKey, "Toggle HUD", top + 156, mx, my);

            button(g, x, top + 190, 110, "Reset today", false, mx, my, () -> {
                cfg.startMoney = cfg.nowMoney;
                save();
            });

        } else if (tab == 8) {
            g.text(font, "Buy Protection", x, top + 12, accent());
            g.text(font, "Warn from price", x, top + 44, 0xFFFFFFFF);
            g.text(font, "Confirmation method:", x, top + 80, 0xFFFFFFFF);
            boolean dbl = cfg.buyMode.equalsIgnoreCase("double");
            button(g, x, top + 96, 110, "Double click", dbl, mx, my, () -> { cfg.buyMode = "double"; save(); });
            button(g, x + 120, top + 96, 110, "Popup", !dbl, mx, my, () -> { cfg.buyMode = "popup"; save(); });

        } else if (tab == 9) {
            g.text(font, "Payment Protection", x, top + 12, accent());
            g.text(font, "Confirm /pay from", x, top + 44, 0xFFFFFFFF);
            g.text(font, "Use values such as 250k, 1.5m or 2b.", x, top + 66, 0xFFCBD5E1);
            g.text(font, "Incoming payments", x, top + 108, accent());
            g.text(font, "Fireworks from", x, top + 134, 0xFFFFFFFF);
            button(g, x, top + 160, 120, "Test fireworks", false, mx, my, () -> {
                celebrateText = "Test paid you $10.00m!";
                celebrateAt = System.currentTimeMillis();
            });
            Hud.draw(g);

        } else if (tab == 10) {
            stats(g, "Profit", cfg.profit, cfg.profitHistory.stream()
                    .map(p -> new double[]{p.time, p.value}).toList(), mx, my);
            cards(g, Core::profitFor);
            button(g, x, top + 214, 90, "Wipe history", false, mx, my, () -> Minecraft.getInstance().gui.setScreen(
                    new Confirm("Wipe all profit history?", "PROFIT", "WIPE", Core::resetProfit)));
            button(g, x + 100, top + 214, 100, cfg.profitRunning ? "Pause" : "Resume", false, mx, my, () -> {
                if (cfg.profitRunning) stopProfit();
                else startProfit();
            });
            g.text(font, "Set profit to:", x, top + 236, 0xFFCBD5E1);

        } else if (tab == 11) {
            stats(g, "Balance", cfg.nowMoney, cfg.balanceHistory.stream()
                    .map(p -> new double[]{p.time, p.value}).toList(), mx, my);
            cards(g, Core::balanceFor);
            button(g, x, top + 214, 90, "Wipe history", false, mx, my, () -> Minecraft.getInstance().gui.setScreen(
                    new Confirm("Wipe all balance history?", "BALANCE", "WIPE", Core::wipeBalanceHistory)));
            g.text(font, "Type /bal to sync your balance.", x, top + 236, 0xFFCBD5E1);

        } else if (tab == 13) {
            g.text(font, "Purchase history (click a row to delete)", x, top + 12, accent());
            button(g, x + 270, top + 8, 70, "Wipe all", false, mx, my, () -> Minecraft.getInstance().gui.setScreen(
                    new Confirm("Wipe all purchases?", "PURCHASES", "WIPE", () -> { cfg.buys.clear(); save(); })));
            var bought = new ArrayList<>(cfg.buys);
            Collections.reverse(bought);
            var date = java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.US)
                    .withZone(java.time.ZoneId.systemDefault());
            list(g, bought.stream().map(b -> new String[]{b.n + "x " + b.item, fmt(b.each * b.n),
                    b.time > 0 ? date.format(java.time.Instant.ofEpochMilli(b.time)) : ""}).toList(),
                    30, mx, my, i -> { cfg.buys.remove(bought.get(i)); save(); });
        }

        super.extractRenderState(g, mx, my, delta);
    }

    private void toggle(GuiGraphicsExtractor g, int i, String label, boolean on, int mx, int my, Runnable run) {
        button(g, left + 108 + (i % 3) * 115, top + 192 + (i / 3) * 19, 110,
                label + (on ? ": on" : ": off"), on, mx, my, () -> { run.run(); save(); });
    }

    private void slider(GuiGraphicsExtractor g, int id, String label, int value, int min, int max) {
        int x = left + 188, y = top + 116 + id * 18;
        g.text(font, label, left + 108, y + 1, 0xFFFFFFFF);
        round(g, x, y + 3, 220, 4, 2, 0xFF334155);
        int knob = x + Math.max(0, Math.min(220, (value - min) * 220 / (max - min)));
        round(g, x, y + 3, Math.max(4, knob - x), 4, 2, accent());
        round(g, knob - 5, y, 10, 10, 5, 0xFFFFFFFF);
        g.text(font, value + "%", x + 228, y + 1, 0xFFFFFFFF);
    }

    private void slide(double mouseX) {
        double k = Math.max(0, Math.min(1, (mouseX - left - 188) / 220.0));
        if (slider == 0) cfg.opacity = 20 + (int) Math.round(k * 80);
        else if (slider == 1) cfg.menuOpacity = 20 + (int) Math.round(k * 80);
        else cfg.hudScale = 50 + (int) Math.round(k * 150);
    }

    private void bind(GuiGraphicsExtractor g, KeyMapping key, String label, int y, int mx, int my) {
        g.text(font, label, left + 108, y + 3, 0xFFFFFFFF);
        button(g, left + 208, y, 130, waiting == key ? "Press a key..." : key.getTranslatedKeyMessage().getString(),
                waiting == key, mx, my, () -> waiting = key);
    }

    private void stats(GuiGraphicsExtractor g, String title, double now, List<double[]> points, int mx, int my) {
        int x = left + 108;
        g.text(font, title + ": " + (title.equals("Profit") ? signed(now) : fmt(now)), x, top + 12, accent());

        for (int i = 0; i < TIMES.length; i++) {
            int index = i;
            button(g, x + i * 42, top + 66, 38, TIMES[i], time == i, mx, my, () -> time = index);
        }

        // sloupce = změna v každém z 34 úseků zvoleného období
        round(g, x, top + 86, 340, 122, 6, 0xFF0F1B33);
        if (points.size() < 2) {
            g.text(font, "No history yet", x + 130, top + 143, 0xFFCBD5E1);
            return;
        }
        long end = System.currentTimeMillis(), step = MS[time] / 34;
        double[] change = new double[34];
        double previous = points.get(0)[1], biggest = 1;
        int p = 0;
        for (; p < points.size() && points.get(p)[0] <= end - MS[time]; p++) previous = points.get(p)[1];
        for (int i = 0; i < 34; i++) {
            double value = previous;
            for (; p < points.size() && points.get(p)[0] <= end - MS[time] + step * (i + 1); p++) value = points.get(p)[1];
            change[i] = value - previous;
            previous = value;
            biggest = Math.max(biggest, Math.abs(change[i]));
        }
        int middle = top + 147;
        g.fill(x + 4, middle, x + 336, middle + 1, 0xFF475569);
        for (int i = 0; i < 34; i++) {
            int h = (int) Math.ceil(Math.abs(change[i]) / biggest * 54);
            if (h == 0) continue;
            int bx = x + 4 + i * 10;
            g.fill(bx, change[i] > 0 ? middle - h : middle + 1, bx + 7, change[i] > 0 ? middle : middle + 1 + h, sign(change[i]));
            if (mx >= bx && mx < bx + 10 && my >= top + 86 && my < top + 208) {
                g.text(font, signed(change[i]), x + 8, top + 90, 0xFFFFFFFF);
            }
        }
    }

    private void cards(GuiGraphicsExtractor g, java.util.function.LongFunction<Double> change) {
        String[] names = {"Hour", "Day", "Week", "Month"};
        int[] which = {0, 1, 3, 4};
        for (int i = 0; i < 4; i++) {
            int x = left + 108 + i * 86;
            double value = change.apply(MS[which[i]]);
            round(g, x, top + 28, 82, 30, 6, 0xFF172A4D);
            g.text(font, names[i], x + 6, top + 32, 0xFFCBD5E1);
            g.text(font, signed(value), x + 6, top + 44, sign(value));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (waiting != null) {
            if (e.key() != InputConstants.KEY_ESCAPE) {
                waiting.setKey(InputConstants.getKey(e));
                KeyMapping.resetMapping();
                Minecraft.getInstance().options.save();
            }
            waiting = null;
            return true;
        }
        return super.keyPressed(e);
    }

    private void pick(
            GuiGraphicsExtractor g,
            int from,
            int lines,
            int mx,
            int my
    ) {
        String query = search.toLowerCase(Locale.ROOT)
                .replace(' ', '_');

        var ids = icons().keySet()
                .stream()
                .filter(id -> id.contains(query))
                .toList();

        int cols = 18;

        int start = tab == 5
                ? Math.min(scroll, Math.max(0, (ids.size() - 1) / cols)) * cols
                : 0;

        for (int i = 0; i < cols * lines && start + i < ids.size(); i++) {
            String id = ids.get(start + i);

            int x = left + 108 + (i % cols) * 18;
            int y = top + from + (i / cols) * 18;

            boolean hover = mx >= x
                    && mx < x + 18
                    && my >= y
                    && my < y + 18;

            if (id.equals(picked) || hover) {
                g.fill(
                        x,
                        y,
                        x + 18,
                        y + 18,
                        color(cfg.accent, 90)
                );
            }

            g.item(icons().get(id), x + 1, y + 1);

            if (hover) {
                g.text(
                        font,
                        name(id),
                        left + 108,
                        top + from + lines * 18 + 2,
                        accent()
                );
            }

            zones.add(new Zone(x, y, 18, 18, () -> picked = id));
        }
    }

    private void list(
            GuiGraphicsExtractor g,
            List<String[]> data,
            int from,
            int mx,
            int my,
            Consumer<Integer> click
    ) {
        int y = top + from;
        int x = left + 108;

        int start = Math.min(scroll, Math.max(0, data.size() - 1));

        for (int i = start;
             i < data.size() && y + 18 <= top + H - 4;
             i++, y += 19) {

            String[] row = data.get(i);

            boolean hover = mx >= x
                    && mx < x + 338
                    && my >= y
                    && my < y + 18;

            round(g, x, y, 338, 18, 5, hover ? 0xFF334A7D : 0xFF172A4D);

            var icon = icons().get(row[0].split(" ")[0]);
            if (icon == null) {
                String wanted = row[0].replaceFirst("^\\d+x ", "");
                icon = icons().values().stream().filter(s -> s.getHoverName().getString().equalsIgnoreCase(wanted))
                        .findFirst().orElse(null);
            }

            if (icon != null) {
                g.item(icon, x + 2, y + 1);
            }

            g.text(font, row[0], x + 22, y + 5, text());
            g.text(font, row[1], x + 185, y + 5, accent());

            g.text(
                    font,
                    row[2],
                    x + 278,
                    y + 5,
                    row[2].startsWith("-")
                            ? sign(-1)
                            : sign(1)
            );

            if (click != null) {
                int index = i;
                zones.add(
                        new Zone(
                                x,
                                y,
                                338,
                                18,
                                () -> click.accept(index)
                        )
                );
            }
        }
    }

    @Override
    public boolean mouseClicked(
            MouseButtonEvent e,
            boolean doubleClick
    ) {
        if (tab == 6) {
            if (e.x() >= left + 184 && e.x() <= left + 412 && e.y() >= top + 114 && e.y() < top + 168) {
                slider = Math.min(2, (int) (e.y() - top - 114) / 18);
                slide(e.x());
                return true;
            }
            Hud.Bounds[] all = {Hud.mainBounds(), Hud.eventBounds(), Hud.profitBounds(), Hud.noteBounds()};
            boolean[] shown = {cfg.hud, cfg.showEvents, cfg.hud, cfg.hud};
            for (int i = 0; i < all.length; i++) {
                if (shown[i] && Hud.contains(all[i], e.x(), e.y())) {
                    dragTarget = i + 1;
                    dragOffsetX = (int) e.x() - all[i].x();
                    dragOffsetY = (int) e.y() - all[i].y();
                    return true;
                }
            }
        }

        for (Zone z : List.copyOf(zones)) {
            if (e.x() >= z.x()
                    && e.x() < z.x() + z.w()
                    && e.y() >= z.y()
                    && e.y() < z.y() + z.h()) {

                z.run().run();
                return true;
            }
        }

        return super.mouseClicked(e, doubleClick);
    }

    private boolean follow(double mouseX, double mouseY) {
        if (slider >= 0) {
            slide(mouseX);
            return true;
        }

        if (tab == 6 && dragTarget != 0) {
            int newX = (int) mouseX - dragOffsetX;
            int newY = (int) mouseY - dragOffsetY;

            if (dragTarget == 1) {
                cfg.hudX = newX;
                cfg.hudY = newY;
            } else if (dragTarget == 2) {
                cfg.eventX = newX;
                cfg.eventY = newY;
            } else if (dragTarget == 3) {
                cfg.profitX = newX;
                cfg.profitY = newY;
            } else if (dragTarget == 4) {
                cfg.noteX = newX;
                cfg.noteY = newY;
            }

            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        return follow(e.x(), e.y()) || super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        dragTarget = 0;
        slider = -1;
        save();
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(
            double x,
            double y,
            double sx,
            double sy
    ) {
        scroll = Math.max(0, scroll - (int) Math.signum(sy));
        return true;
    }

    @Override
    public void removed() {
        Hud.preview = false;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
