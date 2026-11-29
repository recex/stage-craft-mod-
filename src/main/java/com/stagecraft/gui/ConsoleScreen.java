package com.stagecraft.gui;

import com.stagecraft.controller.Param;
import com.stagecraft.controller.ParamChange;
import com.stagecraft.controller.StageData;
import com.stagecraft.dmx.DmxPersonality;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.networking.ApplyPacket;
import com.stagecraft.networking.ControlPacket;
import com.stagecraft.networking.DataPacket;
import com.stagecraft.networking.PresetPacket;
import com.stagecraft.networking.RequestPacket;
import com.stagecraft.networking.ShowPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.timeline.ShowCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Controladora STAGECRAFT: Dashboard, Fixtures (programmer), Grupos, Cores, DMX (patch + monitor) e Presets.
 * Lista de fixtures fixa à esquerda (seleção múltipla). Alterações vão ao servidor, que valida e sincroniza.
 */
public class ConsoleScreen extends Screen {
    static final int BG = 0xFF0D0F13, PANEL = 0xFF171A21, ACCENT = 0xFF22C7B8, TEXT = 0xFFE6E8EC,
            DIM = 0xFF8A91A0, WARN = 0xFFFF5A5F, SEL = 0xFF14403F;
    private static final int[] PALETTE = {0xFFFFFF, 0xFF0000, 0xFF7F00, 0xFFFF00, 0x7FFF00, 0x00FF00, 0x00FF9F, 0x00FFFF,
            0x0080FF, 0x0000FF, 0x7F00FF, 0xFF00FF, 0xFF0080, 0xFFD6A0, 0xFFB347, 0x7A7A7A};

    private enum Tab {
        DASHBOARD("Dash"), FIXTURE("Fixt"), GROUPS("Grup"), COLOR("Cor"), DMX("DMX"), PRESETS("Pres"),
        TIMELINE("Time"), EFFECTS("Efx"), CUES("Cues"), AI("IA");
        final String label;
        Tab(String label) { this.label = label; }
    }

    /** Lista com rolagem (só geometria; o desenho é feito pela tela). */
    private static final class ListBox {
        int x, y, w, h, scroll;
        final int rowH = 11;

        void set(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }
        int visible() { return Math.max(1, h / rowH); }
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
        void clamp(int count) { scroll = Mth.clamp(scroll, 0, Math.max(0, count - visible())); }
        int rowAt(double mx, double my, int count) {
            if (!contains(mx, my)) return -1;
            int i = scroll + (int) ((my - y) / rowH);
            return i < count ? i : -1;
        }
        void scrollBy(double delta, int count) {
            scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, count - visible()));
        }
    }

    private Tab tab = Tab.DASHBOARD;
    private final ListBox fixList = new ListBox(), groupList = new ListBox(), presetList = new ListBox(),
            patchList = new ListBox();
    private final Map<Param, Float> pending = new EnumMap<>(Param.class);
    int leftW, cx, cy, cw, ch;
    private final TimelineTab timeline = new TimelineTab(this);
    private final EffectsTab effects = new EffectsTab(this);
    private final CuesTab cuesTab = new CuesTab(this);
    private final AiTab ai = new AiTab(this);
    private boolean syncMode = false;
    private int showPick = 0;
    private String nameText = "", uniText = "1", addrText = "1", status = "";
    private int selGroup = -1, selPreset = -1;
    private int colorMode = 0, curR = 255, curG = 255, curB = 255;
    private final float[] hsv = {0F, 0F, 1F};
    private int dmxUniverse = 0, dmxPage = 0, monitorTimer = 0;

    public ConsoleScreen() {
        super(Component.literal("STAGECRAFT 3D"));
    }

    // ------------------------------------------------------------------ utilidades
    static StageData data() { return ClientStageState.data; }
    static Set<BlockPos> selection() { return ClientStageState.selection; }

    // --- API para as abas (TimelineTab, EffectsTab, CuesTab)
    net.minecraft.client.gui.Font font() { return font; }
    void rebuild() { rebuildWidgets(); }
    void setStatus(String s) { status = s; }
    String name() { return nameText; }
    void setName(String n) { nameText = n; }
    CuesTab cues() { return cuesTab; }
    boolean syncMode() { return syncMode; }
    void toggleSync() { syncMode = !syncMode; }

    /** Envia o show de trabalho inteiro ao servidor (ele valida e re-sincroniza). */
    void sendShow() {
        StageNetwork.CHANNEL.sendToServer(new ShowPacket(ShowCodec.write(data().show)));
    }

    ValueSlider slider(int x, int y, int w, String label, float min, float max, float value,
                       Function<Float, String> fmt, Consumer<Float> onChange, Runnable onRelease) {
        return addRenderableWidget(new ValueSlider(x, y, w, 18, label, min, max, value, fmt, onChange, onRelease));
    }

    private ConsoleTab activeTab() {
        return switch (tab) {
            case TIMELINE -> timeline;
            case EFFECTS -> effects;
            case CUES -> cuesTab;
            case AI -> ai;
            default -> null;
        };
    }

    private static String typeName(String id) {
        return Component.translatable("block.stagecraft." + id).getString();
    }

    private List<BlockPos> fixtureList() { return new ArrayList<>(data().fixtures.keySet()); }

    private void queue(Param p, float v) {
        ClientStageState.programmer.put(p, v);
        pending.put(p, v);
    }

    private void sendEdit() {
        CompoundTag t = new CompoundTag();
        data().writeEditable(t);
        StageNetwork.CHANNEL.sendToServer(new DataPacket(t));
    }

    private void applyColor() {
        queue(Param.RED, curR);
        queue(Param.GREEN, curG);
        queue(Param.BLUE, curB);
    }

    private void setRgb(int rgb) {
        curR = (rgb >> 16) & 255;
        curG = (rgb >> 8) & 255;
        curB = rgb & 255;
        rgbToHsv();
    }

    private int rgb() { return (curR << 16) | (curG << 8) | curB; }

    private void rgbToHsv() {
        float r = curR / 255F, g = curG / 255F, b = curB / 255F;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0F;
        if (d > 0F) {
            if (max == r) h = ((g - b) / d) % 6F;
            else if (max == g) h = (b - r) / d + 2F;
            else h = (r - g) / d + 4F;
            h /= 6F;
            if (h < 0F) h += 1F;
        }
        hsv[0] = h;
        hsv[1] = max == 0F ? 0F : d / max;
        hsv[2] = max;
    }

    private void hsvToRgb() {
        setRgbNoHsv(Mth.hsvToRgb(hsv[0], hsv[1], hsv[2]));
    }

    private void setRgbNoHsv(int rgb) {
        curR = (rgb >> 16) & 255;
        curG = (rgb >> 8) & 255;
        curB = rgb & 255;
    }

    private void pushHistory(int rgb) {
        List<Integer> h = data().history;
        h.remove(Integer.valueOf(rgb));
        h.add(0, rgb);
        while (h.size() > 8) h.remove(h.size() - 1);
        sendEdit();
    }

    /** Puxa os valores do primeiro fixture selecionado para os sliders do programmer. */
    private void syncProgrammer() {
        Level lvl = Minecraft.getInstance().level;
        if (lvl == null) return;
        for (BlockPos p : selection()) {
            BlockEntity be = lvl.getBlockEntity(p);
            if (be instanceof FixtureBlockEntity fe) {
                FixtureState st = fe.getState();
                for (Param pr : Param.values()) ClientStageState.programmer.put(pr, pr.get(st));
                setRgb((st.red << 16) | (st.green << 8) | st.blue);
                return;
            }
        }
    }

    private void onSelectionChanged() {
        syncProgrammer();
        rebuildWidgets();
    }

    Button btn(String label, int x, int y, int w, Runnable r) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> r.run()).bounds(x, y, w, 18).build());
    }

    EditBox box(int x, int y, int w, String init, int max, Consumer<String> responder) {
        EditBox e = new EditBox(font, x, y, w, 16, Component.empty());
        e.setMaxLength(max);
        e.setValue(init);
        e.setResponder(responder);
        return addRenderableWidget(e);
    }

    private ValueSlider slider(int x, int y, int w, Param p) {
        return addRenderableWidget(new ValueSlider(x, y, w, 18, p.label(), p.min(), p.max(),
                ClientStageState.programmer.get(p), p::format, v -> queue(p, v), null));
    }

    // ------------------------------------------------------------------ construção
    @Override
    protected void init() {
        leftW = Math.min(150, width / 3);
        cx = leftW + 14;
        cy = 32;
        cw = Math.max(80, width - cx - 6);
        ch = height - cy - 6;

        int tw = (width - 12) / Tab.values().length, i = 0;
        for (Tab t : Tab.values()) {
            addRenderableWidget(Button.builder(Component.literal(t.label), b -> { tab = t; status = ""; rebuildWidgets(); })
                    .bounds(6 + i * tw, 6, tw - 2, 18).build());
            i++;
        }

        fixList.set(6, 46, leftW, height - 46 - 30);
        int bw = (leftW - 4) / 3, by = height - 26;
        btn("Todos", 6, by, bw, () -> { selection().addAll(data().fixtures.keySet()); onSelectionChanged(); });
        btn("Nenhum", 8 + bw, by, bw, () -> { selection().clear(); onSelectionChanged(); });
        btn("Inverter", 10 + 2 * bw, by, bw, () -> {
            Set<BlockPos> inv = new HashSet<>(data().fixtures.keySet());
            inv.removeAll(selection());
            selection().clear();
            selection().addAll(inv);
            onSelectionChanged();
        });

        switch (tab) {
            case FIXTURE -> buildFixture();
            case GROUPS -> buildGroups();
            case COLOR -> buildColor();
            case DMX -> buildDmx();
            case PRESETS -> buildPresets();
            case DASHBOARD -> buildDashboard();
            case TIMELINE -> timeline.build();
            case EFFECTS -> effects.build();
            case CUES -> cuesTab.build();
            case AI -> ai.build();
        }
    }

    private void buildDashboard() {
        btn("Editor 3D", cx + cw - 70, cy + 1, 70, ClientHooks::openEditor);
        btn("Gráf:" + com.stagecraft.configuration.StageCraftConfig.CLIENT.preset.get().label(), cx + cw - 142, cy + 1, 68, () -> {
            com.stagecraft.configuration.StageCraftConfig.CLIENT.preset.get().next().apply(); // troca a predefinição gráfica
            rebuildWidgets();
        });
        box(cx, cy + 142, cw, nameText, 32, t -> nameText = t);
        int bw = (cw - 16) / 5, y = cy + 160;
        btn("<", cx, y, bw, () -> showPick = Math.max(0, showPick - 1));
        btn(">", cx + (bw + 4), y, bw, () -> showPick = Math.min(Math.max(0, data().showNames().size() - 1), showPick + 1));
        btn("Salvar", cx + 2 * (bw + 4), y, bw, () -> {
            if (nameText.isBlank()) { status = "Dê um nome ao show."; return; }
            StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.SAVE_SHOW, 0, 0, nameText.trim(), 0F, 0F, 0F, List.of()));
        });
        btn("Carregar", cx + 3 * (bw + 4), y, bw, () -> {
            List<String> n = data().showNames();
            if (showPick < n.size()) StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.LOAD_SHOW, 0, 0, n.get(showPick), 0F, 0F, 0F, List.of()));
        });
        btn("Excluir", cx + 4 * (bw + 4), y, bw, () -> {
            List<String> n = data().showNames();
            if (showPick < n.size()) StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.DELETE_SHOW, 0, 0, n.get(showPick), 0F, 0F, 0F, List.of()));
        });
    }

    private void buildFixture() {
        int colW = (cw - 6) / 2, rowH = 22, y0 = cy + 16;
        Param[] left = {Param.DIMMER, Param.PAN, Param.TILT, Param.ZOOM, Param.FOCUS};
        Param[] right = {Param.FROST, Param.IRIS, Param.SPEED, Param.STROBE, Param.GOBO_SPIN};
        for (int i = 0; i < 5; i++) {
            slider(cx, y0 + i * rowH, colW, left[i]);
            slider(cx + colW + 6, y0 + i * rowH, colW, right[i]);
        }
        int by = y0 + 5 * rowH + 14, bw = (cw - 8) / 3;
        btn("Gobo -", cx, by, bw, () -> { queue(Param.GOBO, Mth.clamp(Math.round(ClientStageState.programmer.get(Param.GOBO)) - 1, 0, 7)); });
        btn("Gobo +", cx + bw + 4, by, bw, () -> { queue(Param.GOBO, Mth.clamp(Math.round(ClientStageState.programmer.get(Param.GOBO)) + 1, 0, 7)); });
        btn("Prisma", cx + 2 * (bw + 4), by, bw, () -> {
            int p = Math.round(ClientStageState.programmer.get(Param.PRISM));
            queue(Param.PRISM, p == 0 ? 3 : (p == 3 ? 5 : 0));
        });
        btn("Home", cx, by + 22, bw, () -> { queue(Param.PAN, 0F); queue(Param.TILT, 0F); rebuildWidgets(); });
        btn("Cheio", cx + bw + 4, by + 22, bw, () -> { queue(Param.DIMMER, 1F); rebuildWidgets(); });
        btn("Blackout", cx + 2 * (bw + 4), by + 22, bw, () -> { queue(Param.DIMMER, 0F); rebuildWidgets(); });
    }

    private void buildGroups() {
        groupList.set(cx, cy + 66, cw, ch - 66 - 14);
        box(cx, cy + 16, cw, nameText, 32, s -> nameText = s);
        int bw = (cw - 16) / 5, y = cy + 38;
        btn("Novo", cx, y, bw, this::groupNew);
        btn("Renom.", cx + (bw + 4), y, bw, this::groupRename);
        btn("Dupl.", cx + 2 * (bw + 4), y, bw, this::groupDuplicate);
        btn("Excl.", cx + 3 * (bw + 4), y, bw, this::groupDelete);
        btn("Atual.", cx + 4 * (bw + 4), y, bw, this::groupUpdate);
    }

    private void groupNew() {
        if (selection().isEmpty()) { status = "Selecione fixtures para criar o grupo."; return; }
        if (data().groups.size() >= 64) { status = "Limite de 64 grupos."; return; }
        String n = nameText.isBlank() ? "Grupo " + (data().groups.size() + 1) : nameText.trim();
        StageData.Group g = new StageData.Group(n);
        g.members.addAll(selection());
        data().groups.add(g);
        selGroup = data().groups.size() - 1;
        sendEdit();
    }

    private void groupRename() {
        if (selGroup < 0 || selGroup >= data().groups.size() || nameText.isBlank()) { status = "Escolha um grupo e um nome."; return; }
        data().groups.get(selGroup).name = nameText.trim();
        sendEdit();
    }

    private void groupDuplicate() {
        if (selGroup < 0 || selGroup >= data().groups.size() || data().groups.size() >= 64) return;
        StageData.Group src = data().groups.get(selGroup);
        StageData.Group g = new StageData.Group(src.name + " copia");
        g.members.addAll(src.members);
        data().groups.add(g);
        selGroup = data().groups.size() - 1;
        sendEdit();
    }

    private void groupDelete() {
        if (selGroup < 0 || selGroup >= data().groups.size()) return;
        data().groups.remove(selGroup);
        selGroup = -1;
        sendEdit();
    }

    private void groupUpdate() {
        if (selGroup < 0 || selGroup >= data().groups.size()) { status = "Escolha um grupo."; return; }
        StageData.Group g = data().groups.get(selGroup);
        g.members.clear();
        g.members.addAll(selection());
        sendEdit();
    }

    private void buildColor() {
        btn("Modo: " + new String[]{"RGB", "HSV", "CMY"}[colorMode], cx, cy + 14, 70, () -> { colorMode = (colorMode + 1) % 3; rebuildWidgets(); });
        btn("+ Fav", cx + 76, cy + 14, 50, () -> {
            List<Integer> f = data().favorites;
            if (!f.contains(rgb()) && f.size() < 8) { f.add(rgb()); sendEdit(); }
        });
        int y = cy + 36;
        Runnable done = () -> pushHistory(rgb());
        if (colorMode == 0) {
            colorSlider(y, "R", 255, curR, v -> { curR = Math.round(v); rgbToHsv(); applyColor(); }, done);
            colorSlider(y + 22, "G", 255, curG, v -> { curG = Math.round(v); rgbToHsv(); applyColor(); }, done);
            colorSlider(y + 44, "B", 255, curB, v -> { curB = Math.round(v); rgbToHsv(); applyColor(); }, done);
        } else if (colorMode == 1) {
            colorSlider(y, "H", 360, hsv[0] * 360F, v -> { hsv[0] = v / 360F; hsvToRgb(); applyColor(); }, done);
            colorSlider(y + 22, "S", 100, hsv[1] * 100F, v -> { hsv[1] = v / 100F; hsvToRgb(); applyColor(); }, done);
            colorSlider(y + 44, "V", 100, hsv[2] * 100F, v -> { hsv[2] = v / 100F; hsvToRgb(); applyColor(); }, done);
        } else { // CMY: mistura subtrativa
            colorSlider(y, "C", 255, 255 - curR, v -> { curR = 255 - Math.round(v); rgbToHsv(); applyColor(); }, done);
            colorSlider(y + 22, "M", 255, 255 - curG, v -> { curG = 255 - Math.round(v); rgbToHsv(); applyColor(); }, done);
            colorSlider(y + 44, "Y", 255, 255 - curB, v -> { curB = 255 - Math.round(v); rgbToHsv(); applyColor(); }, done);
        }
    }

    private void colorSlider(int y, String label, float max, float value, Consumer<Float> onChange, Runnable onRelease) {
        addRenderableWidget(new ValueSlider(cx, y, cw, 18, label, 0F, max, value,
                v -> Integer.toString(Math.round(v)), onChange, onRelease));
    }

    private void buildPresets() {
        presetList.set(cx, cy + 66, cw, ch - 66 - 14);
        box(cx, cy + 16, cw, nameText, 32, s -> nameText = s);
        int bw = (cw - 8) / 3, y = cy + 38;
        btn("Salvar", cx, y, bw, () -> {
            if (nameText.isBlank() || selection().isEmpty()) { status = "Dê um nome e selecione fixtures."; return; }
            StageNetwork.CHANNEL.sendToServer(new PresetPacket(PresetPacket.SAVE, nameText.trim(), new ArrayList<>(selection())));
        });
        btn("Chamar", cx + bw + 4, y, bw, () -> {
            if (selPreset < 0 || selPreset >= data().presets.size()) { status = "Escolha um preset."; return; }
            StageNetwork.CHANNEL.sendToServer(new PresetPacket(PresetPacket.RECALL, data().presets.get(selPreset).name, new ArrayList<>()));
        });
        btn("Excluir", cx + 2 * (bw + 4), y, bw, () -> {
            if (selPreset < 0 || selPreset >= data().presets.size()) return;
            StageNetwork.CHANNEL.sendToServer(new PresetPacket(PresetPacket.DELETE, data().presets.get(selPreset).name, new ArrayList<>()));
            selPreset = -1;
        });
    }

    private void buildDmx() {
        int half = (cw - 4) / 2;
        btn("Auto-patch", cx, cy + 14, half, () -> {
            int n = data().autoPatch();
            status = n + " fixture(s) endereçado(s).";
            sendEdit();
        });
        btn("Limpar sel.", cx + half + 4, cy + 14, half, () -> {
            for (BlockPos p : selection()) data().patch.remove(p);
            sendEdit();
        });
        box(cx + 12, cy + 36, 28, uniText, 2, s -> uniText = s);
        box(cx + 80, cy + 36, 36, addrText, 3, s -> addrText = s);
        btn("Patchar sel.", cx + 122, cy + 35, Math.max(60, cw - 122), this::patchSelected);
        int q = (cw - 12) / 4, y = cy + 58;
        btn("U -", cx, y, q, () -> { dmxUniverse = Math.max(0, dmxUniverse - 1); monitorTimer = 99; });
        btn("U +", cx + q + 4, y, q, () -> { dmxUniverse = Math.min(StageData.UNIVERSES - 1, dmxUniverse + 1); monitorTimer = 99; });
        btn("Pág -", cx + 2 * (q + 4), y, q, () -> dmxPage = Math.max(0, dmxPage - 1));
        btn("Pág +", cx + 3 * (q + 4), y, q, () -> dmxPage = Math.min(7, dmxPage + 1));
        patchList.set(cx, cy + 92, cw, 44);
        monitorTimer = 99; // pede o monitor já no próximo tick
    }

    private void patchSelected() {
        int u, a;
        try {
            u = Integer.parseInt(uniText.trim());
            a = Integer.parseInt(addrText.trim());
        } catch (NumberFormatException e) { status = "Universo/endereço inválido."; return; }
        if (u < 1 || u > StageData.UNIVERSES || a < 1 || a > 512) { status = "Universo 1-16, endereço 1-512."; return; }
        if (selection().isEmpty()) { status = "Selecione fixtures."; return; }
        for (BlockPos p : selection()) {
            int fp = data().footprint(p);
            if (a + fp - 1 > 512) { status = "Não cabe no universo " + u + "."; break; }
            data().patch.put(p, new StageData.Patch(u - 1, a));
            a += fp;
        }
        sendEdit();
    }

    // ------------------------------------------------------------------ tick
    @Override
    public void tick() {
        ConsoleTab at = activeTab();
        if (at != null) at.tick();
        if (!pending.isEmpty()) {
            if (!selection().isEmpty()) {
                List<ParamChange> cs = new ArrayList<>();
                pending.forEach((p, v) -> cs.add(new ParamChange(p, v)));
                StageNetwork.CHANNEL.sendToServer(new ApplyPacket(new ArrayList<>(selection()), cs));
            }
            pending.clear();
        }
        if (tab == Tab.DMX && ++monitorTimer >= 10) {
            monitorTimer = 0;
            StageNetwork.CHANNEL.sendToServer(new RequestPacket(RequestPacket.MONITOR, dmxUniverse));
        }
    }

    @Override
    public boolean isPauseScreen() { return false; } // o show continua rodando

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, BG);
        g.fill(0, 0, width, 30, PANEL);
        g.fill(4, 32, leftW + 8, height - 4, PANEL);
        g.fill(cx - 4, 32, width - 2, height - 4, PANEL);

        g.drawString(font, "Fixtures  " + selection().size() + "/" + data().fixtures.size(), 8, 36, ACCENT, false);
        drawFixtureList(g);

        switch (tab) {
            case DASHBOARD -> drawDashboard(g);
            case FIXTURE -> drawFixture(g);
            case GROUPS -> drawGroups(g);
            case COLOR -> drawColor(g);
            case DMX -> drawDmx(g);
            case PRESETS -> drawPresets(g);
            case TIMELINE, EFFECTS, CUES, AI -> activeTab().render(g, mx, my);
        }
        if (!status.isEmpty()) g.drawString(font, status, cx, height - 14, WARN, false);
        super.render(g, mx, my, pt);
    }

    private void drawFixtureList(GuiGraphics g) {
        List<BlockPos> list = fixtureList();
        fixList.clamp(list.size());
        for (int r = 0; r < fixList.visible(); r++) {
            int idx = fixList.scroll + r;
            if (idx >= list.size()) break;
            BlockPos p = list.get(idx);
            int y = fixList.y + r * fixList.rowH;
            boolean sel = selection().contains(p);
            if (sel) g.fill(fixList.x, y, fixList.x + fixList.w, y + fixList.rowH, SEL);
            StageData.Patch pa = data().patch.get(p);
            String right = pa == null ? "" : String.format(Locale.ROOT, "U%d:%03d", pa.universe() + 1, pa.address());
            int rw = font.width(right);
            String name = (idx + 1) + " " + typeName(data().fixtures.get(p));
            g.drawString(font, font.plainSubstrByWidth(name, fixList.w - rw - 6), fixList.x + 2, y + 2, sel ? TEXT : DIM, false);
            g.drawString(font, right, fixList.x + fixList.w - rw - 2, y + 2, ACCENT, false);
        }
    }

    private void drawDashboard(GuiGraphics g) {
        StageData d = data();
        Level lvl = Minecraft.getInstance().level;
        int loaded = 0;
        if (lvl != null) for (BlockPos p : d.fixtures.keySet()) if (lvl.hasChunkAt(p)) loaded++;
        Set<Integer> unis = new HashSet<>();
        int chans = 0;
        for (Map.Entry<BlockPos, StageData.Patch> e : d.patch.entrySet()) {
            unis.add(e.getValue().universe());
            chans += d.footprint(e.getKey());
        }
        int y = cy + 4;
        g.drawString(font, "PAINEL GERAL  •  papel: " + com.stagecraft.controller.StageRole.byOrdinal(ClientStageState.role).label()
                + "  •  " + Math.round(ClientStageState.bpm) + " BPM", cx, y, ACCENT, false);
        if (ClientStageState.role == 0) {
            g.drawString(font, "Sem acesso: peça a um operador do servidor (/stagecraft role).", cx, cy + 142, WARN, false);
        }
        g.drawString(font, "Equipamentos conectados: " + d.fixtures.size() + "  (carregados: " + loaded + ")", cx, y += 13, TEXT, false);
        g.drawString(font, "Universos DMX em uso: " + unis.size() + "   Canais patcheados: " + chans, cx, y += 11, TEXT, false);
        g.drawString(font, "Grupos: " + d.groups.size() + "   Presets: " + d.presets.size(), cx, y += 11, TEXT, false);
        int playing = 0;
        for (int i = 0; i < 8; i++) if (ClientStageState.execState[i] == 1) playing++;
        g.drawString(font, "Shows salvos: " + d.showNames().size() + "   Cenas ativas (executores rodando): " + playing
                + "   Master: " + Math.round(d.grandMaster * 100F) + "%" + (d.blackout ? "  BLACKOUT" : ""), cx, y += 11, DIM, false);
        String st = d.fixtures.isEmpty() ? "sem equipamentos" : (loaded == d.fixtures.size() ? "OK" : "alguns fixtures fora do alcance");
        g.drawString(font, "Status do sistema: " + st, cx, y += 11, loaded == d.fixtures.size() ? ACCENT : WARN, false);
        List<String> shows = d.showNames();
        g.drawString(font, shows.isEmpty() ? "Shows salvos: nenhum  (nome + Salvar guarda o show atual)"
                : "Show " + (Math.min(showPick, shows.size() - 1) + 1) + "/" + shows.size() + ": " + shows.get(Math.min(showPick, shows.size() - 1)),
                cx, cy + 182, ACCENT, false);
        y += 16;
        int col = 0, colW = Math.max(100, cw / 2), row = 0;
        for (Map.Entry<String, Integer> e : d.typeCounts().entrySet()) {
            String line = typeName(e.getKey()) + " x" + e.getValue();
            g.drawString(font, font.plainSubstrByWidth(line, colW - 6), cx + col * colW, y + row * 10, DIM, false);
            if (++row >= 6) { row = 0; col++; if (col > 1) break; }
        }
    }

    private void drawFixture(GuiGraphics g) {
        g.drawString(font, "PROGRAMMER — " + selection().size() + " fixture(s) selecionado(s)", cx, cy + 4, ACCENT, false);
        int by = cy + 16 + 5 * 22;
        g.drawString(font, "Gobo " + Math.round(ClientStageState.programmer.get(Param.GOBO))
                + "   Prisma " + Math.round(ClientStageState.programmer.get(Param.PRISM)), cx, by + 2, TEXT, false);
        if (selection().isEmpty()) g.drawString(font, "Selecione fixtures na lista à esquerda.", cx, by + 64, DIM, false);
    }

    private void drawGroups(GuiGraphics g) {
        List<StageData.Group> gs = data().groups;
        g.drawString(font, "GRUPOS (" + gs.size() + ")  nome:", cx, cy + 4, ACCENT, false);
        groupList.clamp(gs.size());
        for (int r = 0; r < groupList.visible(); r++) {
            int idx = groupList.scroll + r;
            if (idx >= gs.size()) break;
            int y = groupList.y + r * groupList.rowH;
            if (idx == selGroup) g.fill(groupList.x, y, groupList.x + groupList.w, y + groupList.rowH, SEL);
            g.drawString(font, gs.get(idx).name + "  (" + gs.get(idx).members.size() + ")", groupList.x + 2, y + 2,
                    idx == selGroup ? TEXT : DIM, false);
        }
    }

    private void drawPresets(GuiGraphics g) {
        List<StageData.Preset> ps = data().presets;
        g.drawString(font, "PRESETS (" + ps.size() + ")  nome:", cx, cy + 4, ACCENT, false);
        presetList.clamp(ps.size());
        for (int r = 0; r < presetList.visible(); r++) {
            int idx = presetList.scroll + r;
            if (idx >= ps.size()) break;
            int y = presetList.y + r * presetList.rowH;
            if (idx == selPreset) g.fill(presetList.x, y, presetList.x + presetList.w, y + presetList.rowH, SEL);
            g.drawString(font, ps.get(idx).name + "  (" + ps.get(idx).states.size() + " fixtures)", presetList.x + 2, y + 2,
                    idx == selPreset ? TEXT : DIM, false);
        }
    }

    // --- cores
    private int sw() { return Math.max(8, Math.min(14, (cw - 4) / 17)); }
    private int palY() { return cy + 134; }
    private int rowY() { return cy + 162; }
    private int favX() { return cx + 8 * (sw() + 1) + 12; }

    private void swatch(GuiGraphics g, int x, int y, int rgb) {
        int s = sw();
        g.fill(x, y, x + s, y + s, 0xFF000000 | rgb);
        if (rgb == rgb()) g.renderOutline(x - 1, y - 1, s + 2, s + 2, TEXT);
    }

    private void drawColor(GuiGraphics g) {
        g.drawString(font, "SELETOR DE COR", cx + 134, cy + 18, ACCENT, false);
        g.fill(cx, cy + 104, cx + 40, cy + 120, 0xFF000000 | rgb());
        g.drawString(font, String.format(Locale.ROOT, "#%06X", rgb()), cx + 46, cy + 108, TEXT, false);
        g.drawString(font, "Paleta", cx, palY() - 10, DIM, false);
        for (int i = 0; i < PALETTE.length; i++) swatch(g, cx + i * (sw() + 1), palY(), PALETTE[i]);
        g.drawString(font, "Histórico", cx, rowY() - 10, DIM, false);
        g.drawString(font, "Favoritos", favX(), rowY() - 10, DIM, false);
        List<Integer> h = data().history, f = data().favorites;
        for (int i = 0; i < h.size(); i++) swatch(g, cx + i * (sw() + 1), rowY(), h.get(i));
        for (int i = 0; i < f.size(); i++) swatch(g, favX() + i * (sw() + 1), rowY(), f.get(i));
    }

    private boolean colorClick(double mx, double my, int btn) {
        int s = sw();
        if (my >= palY() && my < palY() + s) {
            int i = (int) ((mx - cx) / (s + 1));
            if (mx >= cx && i >= 0 && i < PALETTE.length) { pickColor(PALETTE[i]); return true; }
        }
        if (my >= rowY() && my < rowY() + s) {
            int hi = (int) ((mx - cx) / (s + 1));
            if (mx >= cx && hi >= 0 && hi < data().history.size()) { pickColor(data().history.get(hi)); return true; }
            int fi = (int) ((mx - favX()) / (s + 1));
            if (mx >= favX() && fi >= 0 && fi < data().favorites.size()) {
                if (btn == 1) { data().favorites.remove(fi); sendEdit(); }
                else pickColor(data().favorites.get(fi));
                return true;
            }
        }
        return false;
    }

    private void pickColor(int rgb) {
        setRgb(rgb);
        applyColor();
        pushHistory(rgb);
        rebuildWidgets();
    }

    // --- DMX
    private void drawDmx(GuiGraphics g) {
        g.drawString(font, "U", cx + 2, cy + 40, DIM, false);
        g.drawString(font, "End.", cx + 52, cy + 40, DIM, false);
        int first = dmxPage * 64 + 1;
        g.drawString(font, "Universo " + (dmxUniverse + 1) + "  •  monitor: canais " + first + "-" + (first + 63),
                cx, cy + 80, ACCENT, false);

        // fixtures deste universo; marca em vermelho os que se sobrepõem
        List<BlockPos> inUni = new ArrayList<>();
        for (Map.Entry<BlockPos, StageData.Patch> e : data().patch.entrySet())
            if (e.getValue().universe() == dmxUniverse) inUni.add(e.getKey());
        patchList.clamp(inUni.size());
        for (int r = 0; r < patchList.visible(); r++) {
            int idx = patchList.scroll + r;
            if (idx >= inUni.size()) break;
            BlockPos p = inUni.get(idx);
            StageData.Patch pa = data().patch.get(p);
            int fp = data().footprint(p);
            boolean clash = false;
            for (BlockPos o : inUni) {
                if (o.equals(p)) continue;
                StageData.Patch po = data().patch.get(o);
                int fo = data().footprint(o);
                if (pa.address() < po.address() + fo && po.address() < pa.address() + fp) { clash = true; break; }
            }
            DmxPersonality per = DmxPersonality.of(FixtureType.fromId(data().fixtures.get(p)));
            String line = String.format(Locale.ROOT, "%03d-%03d  %s  [%s]", pa.address(), pa.address() + fp - 1,
                    typeName(data().fixtures.get(p)), per.label());
            g.drawString(font, font.plainSubstrByWidth(line, cw - 4), cx + 2, patchList.y + r * patchList.rowH + 2,
                    clash ? WARN : TEXT, false);
        }
        if (inUni.isEmpty()) g.drawString(font, "Nenhum fixture neste universo.", cx + 2, patchList.y + 2, DIM, false);

        // monitor de canais (saída DMX real, vinda do servidor)
        byte[] vals = ClientStageState.monitorUniverse == dmxUniverse ? ClientStageState.monitor : new byte[512];
        int cell = Math.max(10, Math.min(15, cw / 16)), gy = cy + 142;
        for (int i = 0; i < 64; i++) {
            int v = vals[dmxPage * 64 + i] & 255;
            int x = cx + (i % 16) * cell, y = gy + (i / 16) * 11;
            g.fill(x, y, x + cell - 1, y + 10, 0xFF000000 | (20 << 16) | ((20 + (v * 140 / 255)) << 8) | (25 + (v * 120 / 255)));
            g.drawString(font, String.format(Locale.ROOT, "%02X", v), x + 1, y + 1, v > 0 ? TEXT : DIM, false);
        }
    }

    // ------------------------------------------------------------------ entrada
    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        ConsoleTab at = activeTab();
        if (at != null && at.mouseClicked(mx, my, btn)) return true;
        List<BlockPos> fl = fixtureList();
        int i = fixList.rowAt(mx, my, fl.size());
        if (i >= 0) {
            BlockPos p = fl.get(i);
            if (!selection().remove(p)) selection().add(p);
            onSelectionChanged();
            return true;
        }
        if (tab == Tab.GROUPS) {
            int gi = groupList.rowAt(mx, my, data().groups.size());
            if (gi >= 0) {
                selGroup = gi;
                StageData.Group grp = data().groups.get(gi);
                nameText = grp.name;
                selection().clear();
                selection().addAll(grp.members);
                onSelectionChanged();
                return true;
            }
        } else if (tab == Tab.PRESETS) {
            int pi = presetList.rowAt(mx, my, data().presets.size());
            if (pi >= 0) {
                selPreset = pi;
                nameText = data().presets.get(pi).name;
                rebuildWidgets();
                return true;
            }
        } else if (tab == Tab.COLOR) {
            return colorClick(mx, my, btn);
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (super.mouseDragged(mx, my, btn, dx, dy)) return true;
        ConsoleTab at = activeTab();
        return at != null && at.mouseDragged(mx, my, btn);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        boolean r = super.mouseReleased(mx, my, btn);
        ConsoleTab at = activeTab();
        return (at != null && at.mouseReleased(mx, my, btn)) || r;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        ConsoleTab at = activeTab();
        if (at != null && at.mouseScrolled(mx, my, delta)) return true;
        if (fixList.contains(mx, my)) { fixList.scrollBy(delta, data().fixtures.size()); return true; }
        if (tab == Tab.GROUPS && groupList.contains(mx, my)) { groupList.scrollBy(delta, data().groups.size()); return true; }
        if (tab == Tab.PRESETS && presetList.contains(mx, my)) { presetList.scrollBy(delta, data().presets.size()); return true; }
        if (tab == Tab.DMX && patchList.contains(mx, my)) { patchList.scrollBy(delta, data().patch.size()); return true; }
        return super.mouseScrolled(mx, my, delta);
    }
}
