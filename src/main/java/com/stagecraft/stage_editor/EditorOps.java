package com.stagecraft.stage_editor;

import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.core.StageCraft;
import com.stagecraft.core.registry.ModBlocks;
import com.stagecraft.equipment.FixtureBlock;
import com.stagecraft.networking.EditPacket;
import com.stagecraft.networking.EditResultPacket;
import com.stagecraft.networking.StageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Operações do editor de palco, executadas NO SERVIDOR sobre blocos do mod:
 * mover, duplicar, girar, excluir, alinhar, distribuir, colocar, desfazer e projetos.
 * Mover/girar preservam o patch DMX, grupos, presets e cues (remapeamento de posições).
 * Só blocos do namespace "stagecraft" podem ser tocados.
 */
public final class EditorOps {
    public static final int MOVE = 0, DUPLICATE = 1, ROTATE = 2, DELETE = 3, ALIGN = 4, DISTRIBUTE = 5, PLACE = 6,
            UNDO = 7, SAVE_PROJECT = 8, LOAD_PROJECT = 9, DELETE_PROJECT = 10;
    private static final int MAX_BLOCKS = 1024, MAX_OFFSET = 64, UNDO_DEPTH = 20;
    private static final Rotation[] ROT = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** Estado anterior das posições tocadas por uma operação (para o Desfazer). */
    private record Snapshot(Map<BlockPos, BlockState> states, Map<BlockPos, CompoundTag> bes, Map<BlockPos, BlockPos> remap) {}

    private static final Map<UUID, Deque<Snapshot>> UNDO_STACKS = new HashMap<>();

    private EditorOps() {}

    public static boolean isStage(BlockState st) {
        var key = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        return key != null && key.getNamespace().equals(StageCraft.MODID);
    }

    public static void clearUndo() {
        UNDO_STACKS.clear();
    }

    // ------------------------------------------------------------------ entrada
    public static void handle(ServerPlayer p, EditPacket m) {
        ServerLevel level = p.serverLevel();
        StageData d = StageData.get(level);
        List<BlockPos> sel = collect(level, m.targets());
        switch (m.op()) {
            case MOVE -> {
                int[] o = offset(m);
                Map<BlockPos, BlockPos> map = new LinkedHashMap<>();
                for (BlockPos s : sel) map.put(s, s.offset(o[0], o[1], o[2]));
                applyMap(p, level, d, map, false, s -> s, "Movido.");
            }
            case DUPLICATE -> {
                int[] o = offset(m);
                Map<BlockPos, BlockPos> map = new LinkedHashMap<>();
                for (BlockPos s : sel) map.put(s, s.offset(o[0], o[1], o[2]));
                applyMap(p, level, d, map, true, s -> s, "Duplicado.");
            }
            case ROTATE -> rotate(p, level, d, sel, m.arg());
            case DELETE -> delete(p, level, d, sel);
            case ALIGN -> align(p, level, d, sel, m.arg(), m.arg2());
            case DISTRIBUTE -> distribute(p, level, d, sel, m.arg());
            case PLACE -> place(p, level, d, m);
            case UNDO -> undo(p, level, d);
            case SAVE_PROJECT -> saveProject(p, level, d, sel, m.name());
            case LOAD_PROJECT -> loadProject(p, level, d, m);
            case DELETE_PROJECT -> {
                if (d.projects.remove(m.name()) != null) {
                    d.setDirty();
                    StageOps.sync(level);
                    reply(p, List.of(), "Projeto excluído.");
                }
            }
            default -> { }
        }
    }

    private static int[] offset(EditPacket m) {
        return new int[]{clampOff(m.dx()), clampOff(m.dy()), clampOff(m.dz())};
    }

    private static int clampOff(int v) {
        return Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, v));
    }

    /** Só posições carregadas que tenham blocos do mod (limite de {@value #MAX_BLOCKS}). */
    private static List<BlockPos> collect(ServerLevel level, List<BlockPos> targets) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos p : targets) {
            if (out.size() >= MAX_BLOCKS) break;
            BlockPos ip = p.immutable();
            if (seen.add(ip) && level.hasChunkAt(ip) && isStage(level.getBlockState(ip))) out.add(ip);
        }
        return out;
    }

    private static void reply(ServerPlayer p, List<BlockPos> selection, String msg) {
        StageNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new EditResultPacket(new ArrayList<>(selection), msg));
    }

    // ------------------------------------------------------------------ núcleo: mover/copiar um mapa origem -> destino
    private static void applyMap(ServerPlayer p, ServerLevel level, StageData d, Map<BlockPos, BlockPos> raw, boolean copy,
                                 UnaryOperator<BlockState> xf, String okMsg) {
        Map<BlockPos, BlockPos> m = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockPos> e : raw.entrySet()) {
            if (!e.getKey().equals(e.getValue())) m.put(e.getKey(), e.getValue().immutable());
        }
        if (m.isEmpty()) { reply(p, new ArrayList<>(raw.keySet()), "Nada a fazer."); return; }
        Set<BlockPos> dests = new HashSet<>(m.values());
        if (dests.size() != m.size()) { reply(p, new ArrayList<>(raw.keySet()), "Falhou: dois blocos iriam para o mesmo lugar."); return; }
        for (BlockPos t : dests) {
            if (!level.hasChunkAt(t) || t.getY() < level.getMinBuildHeight() || t.getY() >= level.getMaxBuildHeight()) {
                reply(p, new ArrayList<>(raw.keySet()), "Falhou: destino fora do mundo ou descarregado.");
                return;
            }
            boolean free = level.getBlockState(t).isAir() || (!copy && m.containsKey(t)); // vazio, ou vaga que será liberada
            if (!free) {
                reply(p, new ArrayList<>(raw.keySet()), "Falhou: destino ocupado em " + t.getX() + " " + t.getY() + " " + t.getZ() + ".");
                return;
            }
        }
        Snapshot snap = snapshot(level, union(m.keySet(), dests), copy ? Map.of() : m);
        Map<BlockPos, BlockState> srcStates = new HashMap<>();
        Map<BlockPos, CompoundTag> srcBes = new HashMap<>();
        for (BlockPos s : m.keySet()) {
            srcStates.put(s, level.getBlockState(s));
            BlockEntity be = level.getBlockEntity(s);
            if (be != null) srcBes.put(s, be.saveWithoutMetadata());
        }
        d.quiet = true;
        d.suspendUnregister = !copy;
        try {
            if (!copy) for (BlockPos s : m.keySet()) level.setBlock(s, Blocks.AIR.defaultBlockState(), 3);
            for (Map.Entry<BlockPos, BlockPos> e : m.entrySet()) {
                BlockState st = xf.apply(srcStates.get(e.getKey()));
                level.setBlock(e.getValue(), st, 3);
                loadBe(level, e.getValue(), st, srcBes.get(e.getKey()));
            }
        } finally {
            d.quiet = false;
            d.suspendUnregister = false;
        }
        if (!copy) d.remap(m);
        d.setDirty();
        StageOps.sync(level);
        push(p, snap);
        reply(p, new ArrayList<>(m.values()), okMsg);
    }

    private static Set<BlockPos> union(Set<BlockPos> a, Set<BlockPos> b) {
        Set<BlockPos> s = new HashSet<>(a);
        s.addAll(b);
        return s;
    }

    private static Snapshot snapshot(ServerLevel level, Set<BlockPos> positions, Map<BlockPos, BlockPos> remap) {
        Map<BlockPos, BlockState> states = new HashMap<>();
        Map<BlockPos, CompoundTag> bes = new HashMap<>();
        for (BlockPos pos : positions) {
            states.put(pos, level.getBlockState(pos));
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null) bes.put(pos, be.saveWithoutMetadata());
        }
        return new Snapshot(states, bes, new HashMap<>(remap));
    }

    private static void loadBe(ServerLevel level, BlockPos pos, BlockState st, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return;
        be.load(tag);
        be.setChanged();
        level.sendBlockUpdated(pos, st, st, 3);
    }

    private static void push(ServerPlayer p, Snapshot s) {
        Deque<Snapshot> dq = UNDO_STACKS.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        dq.push(s);
        while (dq.size() > UNDO_DEPTH) dq.removeLast();
    }

    // ------------------------------------------------------------------ operações
    private static void rotate(ServerPlayer p, ServerLevel level, StageData d, List<BlockPos> sel, int quarter) {
        int k = Math.floorMod(quarter, 4);
        if (sel.isEmpty() || k == 0) { reply(p, sel, "Selecione blocos do palco."); return; }
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos s : sel) {
            minX = Math.min(minX, s.getX()); maxX = Math.max(maxX, s.getX());
            minZ = Math.min(minZ, s.getZ()); maxZ = Math.max(maxZ, s.getZ());
        }
        int cx = Math.floorDiv(minX + maxX, 2), cz = Math.floorDiv(minZ + maxZ, 2);
        Map<BlockPos, BlockPos> map = new LinkedHashMap<>();
        for (BlockPos s : sel) map.put(s, rotatePos(s, cx, cz, k));
        applyMap(p, level, d, map, false, st -> st.rotate(ROT[k]), "Girado " + (90 * k) + "°.");
    }

    /** k quartos de volta no sentido horário (visto de cima): (dx,dz) -> (-dz,dx). */
    private static BlockPos rotatePos(BlockPos s, int cx, int cz, int k) {
        int dx = s.getX() - cx, dz = s.getZ() - cz;
        for (int i = 0; i < k; i++) {
            int nx = -dz;
            dz = dx;
            dx = nx;
        }
        return new BlockPos(cx + dx, s.getY(), cz + dz);
    }

    private static void delete(ServerPlayer p, ServerLevel level, StageData d, List<BlockPos> sel) {
        if (sel.isEmpty()) { reply(p, sel, "Nada selecionado."); return; }
        push(p, snapshot(level, new HashSet<>(sel), Map.of()));
        d.quiet = true;
        try {
            for (BlockPos s : sel) level.setBlock(s, Blocks.AIR.defaultBlockState(), 3);
        } finally {
            d.quiet = false;
        }
        d.setDirty();
        StageOps.sync(level);
        reply(p, List.of(), "Excluídos " + sel.size() + " bloco(s). Use Desfazer para voltar.");
    }

    private static int axisValue(BlockPos p, int axis) {
        return axis == 0 ? p.getX() : (axis == 1 ? p.getY() : p.getZ());
    }

    private static BlockPos withAxis(BlockPos p, int axis, int v) {
        return axis == 0 ? new BlockPos(v, p.getY(), p.getZ()) : (axis == 1 ? new BlockPos(p.getX(), v, p.getZ()) : new BlockPos(p.getX(), p.getY(), v));
    }

    /** axis 0=X 1=Y 2=Z; mode 0=mínimo 1=centro 2=máximo. */
    private static void align(ServerPlayer p, ServerLevel level, StageData d, List<BlockPos> sel, int axis, int mode) {
        if (sel.size() < 2 || axis < 0 || axis > 2) { reply(p, sel, "Selecione 2 ou mais blocos."); return; }
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (BlockPos s : sel) {
            min = Math.min(min, axisValue(s, axis));
            max = Math.max(max, axisValue(s, axis));
        }
        int target = mode == 0 ? min : (mode == 2 ? max : Math.floorDiv(min + max, 2));
        Map<BlockPos, BlockPos> map = new LinkedHashMap<>();
        for (BlockPos s : sel) map.put(s, withAxis(s, axis, target));
        applyMap(p, level, d, map, false, st -> st, "Alinhado.");
    }

    /** Distribui os blocos em intervalos iguais entre o primeiro e o último ao longo do eixo. */
    private static void distribute(ServerPlayer p, ServerLevel level, StageData d, List<BlockPos> sel, int axis) {
        if (sel.size() < 3 || axis < 0 || axis > 2) { reply(p, sel, "Selecione 3 ou mais blocos."); return; }
        List<BlockPos> sorted = new ArrayList<>(sel);
        sorted.sort(Comparator.comparingInt((BlockPos b) -> axisValue(b, axis)));
        int min = axisValue(sorted.get(0), axis), max = axisValue(sorted.get(sorted.size() - 1), axis);
        Map<BlockPos, BlockPos> map = new LinkedHashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            int v = min + Math.round((max - min) * (float) i / (sorted.size() - 1));
            map.put(sorted.get(i), withAxis(sorted.get(i), axis, v));
        }
        applyMap(p, level, d, map, false, st -> st, "Distribuído.");
    }

    private static void place(ServerPlayer p, ServerLevel level, StageData d, EditPacket m) {
        if (m.targets().isEmpty()) return;
        BlockPos clicked = m.targets().get(0);
        Direction face = Direction.from3DDataValue(m.arg());
        BlockPos pos = clicked.relative(face);
        RegistryObject<Block> found = null;
        for (RegistryObject<Block> ro : ModBlocks.BLOCKS.getEntries()) {
            if (ro.getId().getPath().equals(m.name())) found = ro;
        }
        if (found == null) { reply(p, List.of(), "Bloco desconhecido."); return; }
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) { reply(p, List.of(), "Local ocupado."); return; }
        BlockState st = found.get().defaultBlockState();
        if (st.hasProperty(FixtureBlock.HANGING)) st = st.setValue(FixtureBlock.HANGING, face == Direction.DOWN);
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, FACINGS[Math.floorMod(m.arg2(), 4)]);
        }
        if (st.hasProperty(BlockStateProperties.AXIS)) st = st.setValue(BlockStateProperties.AXIS, face.getAxis());
        push(p, snapshot(level, Set.of(pos), Map.of()));
        level.setBlock(pos, st, 3);
        reply(p, List.of(pos), "Colocado: " + m.name() + ".");
    }

    private static void undo(ServerPlayer p, ServerLevel level, StageData d) {
        Deque<Snapshot> dq = UNDO_STACKS.get(p.getUUID());
        if (dq == null || dq.isEmpty()) { reply(p, List.of(), "Nada para desfazer."); return; }
        Snapshot s = dq.pop();
        d.quiet = true;
        d.suspendUnregister = !s.remap().isEmpty();
        try {
            for (Map.Entry<BlockPos, BlockState> e : s.states().entrySet()) level.setBlock(e.getKey(), e.getValue(), 3);
            for (Map.Entry<BlockPos, BlockState> e : s.states().entrySet()) loadBe(level, e.getKey(), e.getValue(), s.bes().get(e.getKey()));
        } finally {
            d.quiet = false;
            d.suspendUnregister = false;
        }
        if (!s.remap().isEmpty()) {
            Map<BlockPos, BlockPos> inv = new HashMap<>();
            s.remap().forEach((from, to) -> inv.put(to, from));
            d.remap(inv);
        }
        d.setDirty();
        StageOps.sync(level);
        List<BlockPos> sel = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : s.states().entrySet()) if (isStage(e.getValue())) sel.add(e.getKey());
        reply(p, sel, "Desfeito.");
    }

    // ------------------------------------------------------------------ projetos (blueprints)
    private static void saveProject(ServerPlayer p, ServerLevel level, StageData d, List<BlockPos> sel, String name) {
        String n = name.trim();
        if (n.isEmpty()) { reply(p, sel, "Dê um nome ao projeto."); return; }
        if (sel.isEmpty()) { reply(p, sel, "Selecione os blocos do projeto."); return; }
        if (!d.projects.containsKey(n) && d.projects.size() >= 32) { reply(p, sel, "Máximo de 32 projetos."); return; }
        int ox = Integer.MAX_VALUE, oy = Integer.MAX_VALUE, oz = Integer.MAX_VALUE;
        for (BlockPos s : sel) {
            ox = Math.min(ox, s.getX()); oy = Math.min(oy, s.getY()); oz = Math.min(oz, s.getZ());
        }
        ListTag blocks = new ListTag();
        for (BlockPos s : sel) {
            CompoundTag c = new CompoundTag();
            c.putInt("X", s.getX() - ox);
            c.putInt("Y", s.getY() - oy);
            c.putInt("Z", s.getZ() - oz);
            c.put("S", NbtUtils.writeBlockState(level.getBlockState(s)));
            BlockEntity be = level.getBlockEntity(s);
            if (be != null) c.put("E", be.saveWithoutMetadata());
            blocks.add(c);
        }
        CompoundTag t = new CompoundTag();
        t.put("Blocks", blocks);
        d.projects.put(n, t);
        d.setDirty();
        StageOps.sync(level);
        reply(p, sel, "Projeto \"" + n + "\" salvo (" + sel.size() + " blocos).");
    }

    private static void loadProject(ServerPlayer p, ServerLevel level, StageData d, EditPacket m) {
        CompoundTag t = d.projects.get(m.name());
        if (t == null || m.targets().isEmpty()) { reply(p, List.of(), "Projeto não encontrado."); return; }
        BlockPos origin = m.targets().get(0);
        int k = Math.floorMod(m.arg(), 4);
        Rotation rot = ROT[k];
        List<BlockPos> dests = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        List<CompoundTag> bes = new ArrayList<>();
        for (Tag x : t.getList("Blocks", Tag.TAG_COMPOUND)) {
            if (dests.size() >= MAX_BLOCKS) break;
            CompoundTag c = (CompoundTag) x;
            BlockState st = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), c.getCompound("S"));
            if (!isStage(st)) continue; // projetos só podem conter blocos do mod
            BlockPos rel = rotatePos(new BlockPos(c.getInt("X"), c.getInt("Y"), c.getInt("Z")), 0, 0, k);
            dests.add(origin.offset(rel));
            states.add(st.rotate(rot));
            bes.add(c.contains("E") ? c.getCompound("E") : null);
        }
        if (dests.isEmpty()) { reply(p, List.of(), "Projeto vazio."); return; }
        for (BlockPos dest : dests) {
            if (!level.hasChunkAt(dest) || dest.getY() < level.getMinBuildHeight() || dest.getY() >= level.getMaxBuildHeight()
                    || !level.getBlockState(dest).isAir()) {
                reply(p, List.of(), "Falhou: espaço ocupado/inválido em " + dest.getX() + " " + dest.getY() + " " + dest.getZ() + ".");
                return;
            }
        }
        push(p, snapshot(level, new HashSet<>(dests), Map.of()));
        d.quiet = true;
        try {
            for (int i = 0; i < dests.size(); i++) {
                level.setBlock(dests.get(i), states.get(i), 3);
                loadBe(level, dests.get(i), states.get(i), bes.get(i));
            }
        } finally {
            d.quiet = false;
        }
        d.setDirty();
        StageOps.sync(level);
        reply(p, dests, "Projeto \"" + m.name() + "\" colado (" + dests.size() + " blocos). O patch DMX deve ser refeito (Auto-patch).");
    }
}
