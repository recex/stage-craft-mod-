package com.stagecraft.stage_editor;

import com.mojang.blaze3d.platform.InputConstants;
import com.stagecraft.core.registry.ModBlocks;
import com.stagecraft.gui.ClientStageState;
import com.stagecraft.networking.EditPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.stage_editor.StageCamera.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Editor de palco 3D. O mundo é desenhado normalmente a partir da câmera orbital (StageCamera);
 * esta tela só traz a barra de ferramentas e trata o mouse/toque: clique seleciona, arrastar orbita
 * (ou seleciona por caixa), botão direito orbita, botão do meio desloca, roda dá zoom.
 * Tudo tem botão equivalente (pensado para quem joga sem teclado).
 */
public class EditorScreen extends Screen {
    private static final int TEXT = 0xFFE6E8EC, DIM = 0xFF8A91A0, ACCENT = 0xFF22C7B8, BAR = 0xB00D0F13;

    private enum Tab {
        CAMERA("Câmera"), EDIT("Editar"), PLACE("Colocar"), PROJECT("Projeto");
        final String label;
        Tab(String label) { this.label = label; }
    }

    private Tab tab = Tab.CAMERA;
    private boolean dragOrbit = true, addMode = false, duplicateMode = false, uiHidden = false, placeActive = false;
    private int alignAxis = 0, alignMode = 0, placeIdx = 0, facingIdx = 0, projPick = 0, projRot = 0, barH = 24;
    private String nameText = "";
    private EditBox nameBox;
    private final List<String> palette = new ArrayList<>();
    private double downX, downY, boxX, boxY;
    private boolean downValid, dragged, boxing;
    private int downBtn;

    public EditorScreen() {
        super(Component.literal("Editor de Palco"));
        for (RegistryObject<Block> ro : ModBlocks.BLOCKS.getEntries()) palette.add(ro.getId().getPath());
        Collections.sort(palette);
    }

    // ------------------------------------------------------------------ utilidades
    private static String blockName(String id) {
        return Component.translatable("block.stagecraft." + id).getString();
    }

    private Button btn(String label, int x, int y, int w, Runnable r) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> r.run()).bounds(x, y, w, 18).build());
    }

    private List<BlockPos> sel() { return new ArrayList<>(EditorState.selection); }

    private static void send(EditPacket p) { StageNetwork.CHANNEL.sendToServer(p); }

    private void need(int minBlocks, Runnable r) {
        if (EditorState.selection.size() < minBlocks) {
            EditorState.message = "Selecione " + (minBlocks > 1 ? minBlocks + " ou mais blocos." : "blocos do palco.");
            return;
        }
        r.run();
    }

    private void nudge(int dx, int dy, int dz) {
        int s = EditorState.step;
        need(1, () -> send(new EditPacket(duplicateMode ? EditorOps.DUPLICATE : EditorOps.MOVE, 0, 0,
                dx * s, dy * s, dz * s, "", sel())));
    }

    /** {cx, cy, cz, extensão}: da seleção, ou dos fixtures da mesa, ou do jogador. */
    private double[] bounds() {
        Collection<BlockPos> pts = !EditorState.selection.isEmpty() ? EditorState.selection : ClientStageState.data.fixtures.keySet();
        if (pts.isEmpty()) {
            Vec3 p = Minecraft.getInstance().player == null ? Vec3.ZERO : Minecraft.getInstance().player.position();
            return new double[]{p.x, p.y + 1D, p.z, 8D};
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : pts) {
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        double ext = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ)) + 1D;
        return new double[]{(minX + maxX) / 2D + 0.5D, (minY + maxY) / 2D + 0.5D, (minZ + maxZ) / 2D + 0.5D, ext};
    }

    private void view(View v) {
        double[] b = bounds();
        StageCamera.setView(v, new Vec3(b[0], b[1], b[2]), b[3]);
    }

    private void pan(double right, double forward) {
        double k = StageCamera.distance * 0.15D;
        StageCamera.pivot = StageCamera.pivot.add(StageCamera.right().scale(right * k)).add(StageCamera.forwardFlat().scale(forward * k));
    }

    // ------------------------------------------------------------------ construção
    @Override
    protected void init() {
        StageCamera.enter();
        if (uiHidden) {
            barH = 0;
            btn("UI", width - 38, 2, 36, () -> { uiHidden = false; rebuildWidgets(); });
            return;
        }
        int tabW = Math.max(40, (width - 3 * 40 - 8) / 4), i = 0;
        for (Tab t : Tab.values()) {
            btn(t.label, 2 + i * tabW, 2, tabW - 2, () -> { tab = t; rebuildWidgets(); });
            i++;
        }
        btn("Sel:" + (addMode ? "Soma" : "Nova"), width - 3 * 40, 2, 38, () -> { addMode = !addMode; rebuildWidgets(); });
        btn("UI", width - 2 * 40, 2, 38, () -> { uiHidden = true; rebuildWidgets(); });
        btn("Sair", width - 40, 2, 38, this::onClose);
        nameBox = null;
        switch (tab) {
            case CAMERA -> { buildCamera(); barH = 66; }
            case EDIT -> { buildEdit(); barH = 98; }
            case PLACE -> { buildPlace(); barH = 66; }
            case PROJECT -> { buildProject(); barH = 66; }
        }
    }

    private void buildCamera() {
        int w6 = (width - 14) / 6;
        String[] names = {"Frente", "Lado", "Topo", "Livre", "Palco", "Centrar"};
        View[] views = {View.FRONT, View.SIDE, View.TOP, View.FREE, View.STAGE, null};
        for (int i = 0; i < 6; i++) {
            View v = views[i];
            btn(names[i], 2 + i * (w6 + 2), 24, w6, () -> {
                if (v == null) {
                    double[] b = bounds();
                    StageCamera.focus(new Vec3(b[0], b[1], b[2]), b[3]);
                } else {
                    view(v);
                }
            });
        }
        int w7 = (width - 16) / 7, y = 44;
        btn("Arr:" + (dragOrbit ? "Orbita" : "Caixa"), 2, y, w7, () -> { dragOrbit = !dragOrbit; rebuildWidgets(); });
        btn("Zoom+", 2 + (w7 + 2), y, w7, () -> StageCamera.distance = Math.max(2D, StageCamera.distance * 0.8D));
        btn("Zoom-", 2 + 2 * (w7 + 2), y, w7, () -> StageCamera.distance = Math.min(150D, StageCamera.distance * 1.25D));
        btn("<", 2 + 3 * (w7 + 2), y, w7, () -> pan(-1, 0));
        btn(">", 2 + 4 * (w7 + 2), y, w7, () -> pan(1, 0));
        btn("^", 2 + 5 * (w7 + 2), y, w7, () -> pan(0, 1));
        btn("v", 2 + 6 * (w7 + 2), y, w7, () -> pan(0, -1));
    }

    private void buildEdit() {
        int w7 = (width - 16) / 7, y = 24;
        btn(duplicateMode ? "Duplicar" : "Mover", 2, y, w7, () -> { duplicateMode = !duplicateMode; rebuildWidgets(); });
        btn("X-", 2 + (w7 + 2), y, w7, () -> nudge(-1, 0, 0));
        btn("X+", 2 + 2 * (w7 + 2), y, w7, () -> nudge(1, 0, 0));
        btn("Y-", 2 + 3 * (w7 + 2), y, w7, () -> nudge(0, -1, 0));
        btn("Y+", 2 + 4 * (w7 + 2), y, w7, () -> nudge(0, 1, 0));
        btn("Z-", 2 + 5 * (w7 + 2), y, w7, () -> nudge(0, 0, -1));
        btn("Z+", 2 + 6 * (w7 + 2), y, w7, () -> nudge(0, 0, 1));

        int w6 = (width - 14) / 6;
        y = 44;
        btn("Passo " + EditorState.step, 2, y, w6, () -> { EditorState.step = EditorState.step >= 8 ? 1 : EditorState.step * 2; rebuildWidgets(); });
        btn("Girar 90", 2 + (w6 + 2), y, w6, () -> need(1, () -> send(new EditPacket(EditorOps.ROTATE, 1, 0, 0, 0, 0, "", sel()))));
        btn("Eixo " + "XYZ".charAt(alignAxis), 2 + 2 * (w6 + 2), y, w6, () -> { alignAxis = (alignAxis + 1) % 3; rebuildWidgets(); });
        btn(new String[]{"Mín", "Centro", "Máx"}[alignMode], 2 + 3 * (w6 + 2), y, w6, () -> { alignMode = (alignMode + 1) % 3; rebuildWidgets(); });
        btn("Alinhar", 2 + 4 * (w6 + 2), y, w6, () -> need(2, () -> send(new EditPacket(EditorOps.ALIGN, alignAxis, alignMode, 0, 0, 0, "", sel()))));
        btn("Distrib.", 2 + 5 * (w6 + 2), y, w6, () -> need(3, () -> send(new EditPacket(EditorOps.DISTRIBUTE, alignAxis, 0, 0, 0, 0, "", sel()))));

        int w5 = (width - 12) / 5;
        y = 64;
        btn("Excluir", 2, y, w5, () -> need(1, () -> send(new EditPacket(EditorOps.DELETE, 0, 0, 0, 0, 0, "", sel()))));
        btn("Desfazer", 2 + (w5 + 2), y, w5, () -> send(EditPacket.of(EditorOps.UNDO, List.of())));
        btn("→ Mesa", 2 + 2 * (w5 + 2), y, w5, () -> { // seleção do editor vira seleção da controladora
            ClientStageState.selection.clear();
            for (BlockPos p : EditorState.selection) if (ClientStageState.data.fixtures.containsKey(p)) ClientStageState.selection.add(p);
            EditorState.message = ClientStageState.selection.size() + " fixture(s) enviados à mesa.";
        });
        btn("Da mesa", 2 + 3 * (w5 + 2), y, w5, () -> {
            EditorState.selection.clear();
            EditorState.selection.addAll(ClientStageState.selection);
        });
        btn("Limpar", 2 + 4 * (w5 + 2), y, w5, () -> EditorState.selection.clear());
    }

    private void buildPlace() {
        int y = 24, nameW = Math.max(40, width - 20 - 20 - 44 - 74 - 12);
        btn("<", 2, y, 20, () -> { placeIdx = Math.floorMod(placeIdx - 1, palette.size()); rebuildWidgets(); });
        btn(blockName(palette.get(placeIdx)), 24, y, nameW, () -> { placeIdx = (placeIdx + 1) % palette.size(); rebuildWidgets(); });
        btn(">", 26 + nameW, y, 20, () -> { placeIdx = (placeIdx + 1) % palette.size(); rebuildWidgets(); });
        btn("Dir:" + "NESW".charAt(facingIdx), 48 + nameW, y, 44, () -> { facingIdx = (facingIdx + 1) % 4; rebuildWidgets(); });
        btn("Colocar:" + (placeActive ? "ON" : "off"), 94 + nameW, y, 74, () -> { placeActive = !placeActive; rebuildWidgets(); });
    }

    private void buildProject() {
        int boxW = Math.max(60, width / 3), bw = Math.max(40, (width - boxW - 12) / 3);
        nameBox = new EditBox(font, 2, 25, boxW, 16, Component.empty());
        nameBox.setMaxLength(32);
        nameBox.setValue(nameText);
        nameBox.setResponder(s -> nameText = s);
        addRenderableWidget(nameBox);
        btn("Salvar", boxW + 4, 24, bw, () -> need(1, () -> send(new EditPacket(EditorOps.SAVE_PROJECT, 0, 0, 0, 0, 0, nameText.trim(), sel()))));
        btn("Carregar", boxW + 6 + bw, 24, bw, () -> {
            List<String> n = ClientStageState.data.projectNames();
            if (n.isEmpty()) { EditorState.message = "Nenhum projeto salvo."; return; }
            if (EditorState.cursor == null) { EditorState.message = "Clique num bloco para definir onde colar."; return; }
            send(new EditPacket(EditorOps.LOAD_PROJECT, projRot, 0, 0, 0, 0, n.get(Math.min(projPick, n.size() - 1)), List.of(EditorState.cursor)));
        });
        btn("Excluir", boxW + 8 + 2 * bw, 24, bw, () -> {
            List<String> n = ClientStageState.data.projectNames();
            if (!n.isEmpty()) send(new EditPacket(EditorOps.DELETE_PROJECT, 0, 0, 0, 0, 0, n.get(Math.min(projPick, n.size() - 1)), List.of()));
        });
        btn("<", 2, 44, 24, () -> projPick = Math.max(0, projPick - 1));
        btn(">", 28, 44, 24, () -> projPick = Math.min(Math.max(0, ClientStageState.data.projectNames().size() - 1), projPick + 1));
        btn("Rot " + (projRot * 90) + "°", 54, 44, 54, () -> { projRot = (projRot + 1) % 4; rebuildWidgets(); });
    }

    // ------------------------------------------------------------------ tick (teclado opcional)
    @Override
    public void tick() {
        if (nameBox != null && nameBox.isFocused()) return;
        long win = Minecraft.getInstance().getWindow().getWindow();
        double sp = StageCamera.distance * 0.02D;
        Vec3 fwd = StageCamera.forwardFlat(), right = StageCamera.right(), d = Vec3.ZERO;
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_W)) d = d.add(fwd);
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_S)) d = d.subtract(fwd);
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_D)) d = d.add(right);
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_A)) d = d.subtract(right);
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_E)) d = d.add(0D, 1D, 0D);
        if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_Q)) d = d.add(0D, -1D, 0D);
        if (d.lengthSqr() > 0D) StageCamera.pivot = StageCamera.pivot.add(d.scale(sp));
    }

    @Override
    public boolean isPauseScreen() { return false; } // o show continua rodando durante a edição

    @Override
    public void removed() {
        StageCamera.exit();
        EditorState.hover = null;
    }

    // ------------------------------------------------------------------ desenho
    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        StageCamera.apply();
        updateHover(mx, my);
        if (!uiHidden) g.fill(0, 0, width, barH, BAR);
        g.fill(0, height - 14, width, height, BAR);
        String status = "Sel " + EditorState.selection.size() + " | passo " + EditorState.step
                + (EditorState.cursor == null ? "" : " | cursor " + EditorState.cursor.getX() + "," + EditorState.cursor.getY() + "," + EditorState.cursor.getZ())
                + (EditorState.message.isEmpty() ? "" : " | " + EditorState.message);
        g.drawString(font, font.plainSubstrByWidth(status, width - 8), 4, height - 11, EditorState.message.startsWith("Falhou") ? 0xFFFF5A5F : TEXT, false);
        if (!uiHidden) {
            if (tab == Tab.PLACE) {
                g.drawString(font, placeActive ? "Toque numa face de bloco para colocar (teto = pendurado)." : "Ligue \"Colocar\" e toque numa face.", 4, 46, DIM, false);
            } else if (tab == Tab.PROJECT) {
                List<String> n = ClientStageState.data.projectNames();
                g.drawString(font, n.isEmpty() ? "Sem projetos. Selecione blocos, dê um nome e Salvar." : "Projeto " + (Math.min(projPick, n.size() - 1) + 1) + "/" + n.size()
                        + ": " + n.get(Math.min(projPick, n.size() - 1)), 112, 48, ACCENT, false);
            } else if (tab == Tab.EDIT) {
                g.drawString(font, "Eixos do mundo: X+ leste, Y+ cima, Z+ sul. Blocos seguem a grade de 1 bloco.", 4, 86, DIM, false);
            }
        }
        if (boxing) {
            int x0 = (int) Math.min(downX, boxX), y0 = (int) Math.min(downY, boxY), x1 = (int) Math.max(downX, boxX), y1 = (int) Math.max(downY, boxY);
            g.fill(x0, y0, x1, y1, 0x3322C7B8);
            g.renderOutline(x0, y0, x1 - x0, y1 - y0, ACCENT);
        }
        super.render(g, mx, my, pt);
    }

    // ------------------------------------------------------------------ picking
    private BlockHitResult rayAt(double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Vec3 from = StageCamera.position();
        Vec3 to = from.add(StageCamera.rayDir(mx, my, width, height).scale(160D));
        return mc.level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.getCameraEntity()));
    }

    private void updateHover(double mx, double my) {
        EditorState.hover = null;
        Level lvl = Minecraft.getInstance().level;
        if (lvl == null || my < barH) return;
        BlockHitResult h = rayAt(mx, my);
        if (h != null && h.getType() == HitResult.Type.BLOCK && EditorOps.isStage(lvl.getBlockState(h.getBlockPos()))) {
            EditorState.hover = h.getBlockPos();
        }
    }

    private void click(double mx, double my) {
        Level lvl = Minecraft.getInstance().level;
        BlockHitResult hit = rayAt(mx, my);
        if (lvl == null) return;
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            if (!addMode) EditorState.selection.clear();
            return;
        }
        BlockPos pos = hit.getBlockPos();
        EditorState.cursor = pos.relative(hit.getDirection());
        if (tab == Tab.PLACE && placeActive) {
            send(new EditPacket(EditorOps.PLACE, hit.getDirection().get3DDataValue(), facingIdx, 0, 0, 0, palette.get(placeIdx), List.of(pos)));
            return;
        }
        BlockState st = lvl.getBlockState(pos);
        if (EditorOps.isStage(st)) {
            if (addMode) {
                if (!EditorState.selection.remove(pos)) EditorState.selection.add(pos);
            } else {
                EditorState.selection.clear();
                EditorState.selection.add(pos);
            }
        } else if (!addMode) {
            EditorState.selection.clear();
        }
    }

    /** Seleção por caixa: blocos do palco num raio de 24 do pivô cujo centro projetado cai no retângulo. */
    private void boxSelect(double x0, double y0, double x1, double y1) {
        Level lvl = Minecraft.getInstance().level;
        if (lvl == null) return;
        double minX = Math.min(x0, x1), maxX = Math.max(x0, x1), minY = Math.min(y0, y1), maxY = Math.max(y0, y1);
        BlockPos c = BlockPos.containing(StageCamera.pivot);
        Set<BlockPos> found = new LinkedHashSet<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r = 24;
        outer:
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    BlockState st = lvl.getBlockState(m);
                    if (st.isAir() || !EditorOps.isStage(st)) continue;
                    double[] s = StageCamera.project(new Vec3(m.getX() + 0.5D, m.getY() + 0.5D, m.getZ() + 0.5D), width, height);
                    if (s != null && s[0] >= minX && s[0] <= maxX && s[1] >= minY && s[1] <= maxY) {
                        found.add(m.immutable());
                        if (found.size() >= 1024) break outer;
                    }
                }
            }
        }
        if (!addMode) EditorState.selection.clear();
        EditorState.selection.addAll(found);
        EditorState.message = found.size() + " bloco(s) na caixa.";
    }

    // ------------------------------------------------------------------ mouse
    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        downX = mx;
        downY = my;
        downBtn = btn;
        downValid = true;
        dragged = false;
        boxing = false;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (super.mouseDragged(mx, my, btn, dx, dy)) return true;
        if (!downValid) return false;
        if (Math.abs(mx - downX) > 4D || Math.abs(my - downY) > 4D) dragged = true;
        if (!dragged) return true;
        if (btn == 1 || (btn == 0 && dragOrbit)) {
            StageCamera.yaw += (float) dx * 0.4F;
            StageCamera.pitch = Mth.clamp(StageCamera.pitch + (float) dy * 0.4F, -89.9F, 90F);
        } else if (btn == 2) {
            double k = StageCamera.distance * 0.0025D;
            StageCamera.pivot = StageCamera.pivot.add(StageCamera.right().scale(-dx * k)).add(StageCamera.forwardFlat().scale(dy * k));
        } else if (btn == 0) {
            boxing = true;
            boxX = mx;
            boxY = my;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        boolean r = super.mouseReleased(mx, my, btn);
        if (!downValid) return r;
        if (btn == downBtn && btn == 0) {
            if (!dragged) click(mx, my);
            else if (boxing) boxSelect(downX, downY, mx, my);
        }
        downValid = false;
        boxing = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        StageCamera.distance = Mth.clamp(StageCamera.distance * Math.pow(0.9D, delta), 2D, 150D);
        return true;
    }
}
