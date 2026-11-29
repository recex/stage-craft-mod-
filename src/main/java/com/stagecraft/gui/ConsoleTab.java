package com.stagecraft.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Uma aba da controladora com estado próprio (mantido enquanto a tela está aberta). */
abstract class ConsoleTab {
    protected final ConsoleScreen s;

    ConsoleTab(ConsoleScreen s) { this.s = s; }

    /** Cria os widgets da aba (chamado a cada rebuild). */
    abstract void build();

    abstract void render(GuiGraphics g, int mx, int my);

    boolean mouseClicked(double mx, double my, int btn) { return false; }
    boolean mouseDragged(double mx, double my, int btn) { return false; }
    boolean mouseReleased(double mx, double my, int btn) { return false; }
    boolean mouseScrolled(double mx, double my, double delta) { return false; }
    void tick() { }
}
