package io.github.ratchette20.createnuclear.client;

import io.github.ratchette20.createnuclear.core.structure.StructureKind;
import io.github.ratchette20.createnuclear.menu.ConsoleMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Interface du pupitre : écran sombre façon cuve en acier, jauges de température, pression et puissance,
 * voyant d'état. Tout est dessiné par code (aucune texture requise) ; elle pourra être habillée plus tard.
 */
public class ConsoleScreen extends AbstractContainerScreen<ConsoleMenu> {

    private static final int W = 230, H = 150;
    private static final int BG = 0xFF14181C, FRAME = 0xFF3C454D, INNER = 0xFF0B0E10, TEXT = 0xFFC9D4DC;
    private static final int GREEN = 0xFF4CD964, AMBER = 0xFFF5A623, RED = 0xFFE5484D, DIM = 0xFF5B6770;

    public ConsoleScreen(ConsoleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, FRAME);
        g.fill(x, y, x + W, y + H, BG);
        g.fill(x + 6, y + 22, x + W - 6, y + H - 6, INNER);

        int signal = menu.field(0);
        if (signal != ConsoleMenu.LIVE) {
            String key = signal == ConsoleMenu.NO_RELAY ? "gui.createnuclear.console.no_relay" : "gui.createnuclear.console.signal_lost";
            g.drawCenteredString(font, Component.translatable(key), x + W / 2, y + H / 2 - 4, signal == ConsoleMenu.LOST ? RED : AMBER);
            return;
        }
        StructureKind[] kinds = StructureKind.values();
        int k = Math.max(0, Math.min(kinds.length - 1, menu.field(1)));
        g.drawString(font, Component.translatable("structure.createnuclear." + kinds[k].id()), x + 8, y + 8, TEXT, false);

        double temp = menu.field(2), press = menu.field(3) / 10.0, power = menu.field(4) / 10.0;
        gauge(g, x + 12, y + 30, "gui.createnuclear.console.temperature", String.format("%.0f °C", temp), temp / 400.0);
        gauge(g, x + 12, y + 62, "gui.createnuclear.console.pressure", String.format("%.1f bar", press), press / 160.0);
        gauge(g, x + 12, y + 94, "gui.createnuclear.console.power", String.format("%.1f MW", power), power / 50.0);

        int status = menu.field(5);
        int col = status == 0 ? GREEN : RED;
        g.fill(x + W - 28, y + 8, x + W - 12, y + 16, col);
        String[] names = {"normal", "overpressure", "overheat"};
        g.drawString(font, Component.translatable("gui.createnuclear.console.status." + names[Math.min(2, Math.max(0, status))]),
                x + 12, y + H - 20, col, false);
        g.drawString(font, Component.translatable("gui.createnuclear.console.fluid", String.format("%.1f", menu.field(6) / 10.0)),
                x + 120, y + H - 20, TEXT, false);
    }

    private void gauge(GuiGraphics g, int x, int y, String labelKey, String value, double ratio) {
        ratio = Math.max(0, Math.min(1, ratio));
        g.drawString(font, Component.translatable(labelKey), x, y, DIM, false);
        g.drawString(font, value, x + W - 24 - font.width(value), y, TEXT, false);
        int w = W - 24;
        g.fill(x, y + 12, x + w, y + 20, 0xFF222A30);
        int color = ratio < 0.7 ? GREEN : ratio < 0.9 ? AMBER : RED;
        g.fill(x, y + 12, x + (int) (w * ratio), y + 20, color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // pas de titre ni d'inventaire du joueur
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
    }
}
