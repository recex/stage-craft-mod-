package com.stagecraft.controller;

import com.stagecraft.dmx.DmxPersonality;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.timeline.ShowCodec;
import com.stagecraft.timeline.ShowData;
import net.minecraft.nbt.StringTag;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Dados da mesa por dimensão (persistidos no mundo): fixtures registrados, grupos, patch DMX,
 * presets e cores. "Editável" = o que o cliente pode alterar (grupos, patch, cores);
 * fixtures e presets só o servidor altera.
 */
public class StageData extends SavedData {
    public static final int UNIVERSES = 16;
    private static final String KEY = "stagecraft_stage";

    public static final class Group {
        public String name;
        public final LinkedHashSet<BlockPos> members = new LinkedHashSet<>();
        public Group(String name) { this.name = name; }
    }

    public record Patch(int universe, int address) {}

    public static final class Preset {
        public String name;
        public final Map<BlockPos, CompoundTag> states = new LinkedHashMap<>();
        public Preset(String name) { this.name = name; }
    }

    public final Map<BlockPos, String> fixtures = new LinkedHashMap<>();
    public final List<Group> groups = new ArrayList<>();
    public final Map<BlockPos, Patch> patch = new LinkedHashMap<>();
    public final List<Preset> presets = new ArrayList<>();
    public final List<Integer> favorites = new ArrayList<>();
    public final List<Integer> history = new ArrayList<>();
    /** Show de trabalho (animações, cue lists, executores) e shows salvos por nome (só no servidor). */
    public ShowData show = new ShowData();
    public final Map<String, CompoundTag> savedShows = new LinkedHashMap<>();
    private final List<String> clientShowNames = new ArrayList<>();
    /** Projetos de palco (blueprints de blocos) por nome; só o servidor guarda o conteúdo. */
    public final Map<String, CompoundTag> projects = new LinkedHashMap<>();
    private final List<String> clientProjectNames = new ArrayList<>();
    /** Flags transitórias de operações em lote do editor (não persistem). */
    public boolean quiet = false, suspendUnregister = false;
    /** Relógio de ritmo: BPM, fonte (0 manual/tap, 1 note blocks de bumbo) e o tick do servidor da última batida marcada. */
    public float bpm = 120F;
    public int beatSource = 0;
    public long beatAnchor = 0L;
    /** Papéis dos jogadores (só relevante no StageData do overworld). */
    private final Map<java.util.UUID, Integer> roles = new LinkedHashMap<>();
    private final Map<java.util.UUID, String> roleNames = new LinkedHashMap<>();
    public float grandMaster = 1F;
    public boolean blackout = false;
    /** Valores DMX de entrada (runtime, não persistem). */
    private final byte[][] dmxIn = new byte[UNIVERSES][512];

    public static StageData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(StageData::load, StageData::new, KEY);
    }

    // ------------------------------------------------------------ registro de fixtures
    /** @return true se era novo (ou mudou de tipo). */
    public boolean registerFixture(BlockPos pos, String typeId) {
        String old = fixtures.put(pos.immutable(), typeId);
        if (typeId.equals(old)) return false;
        setDirty();
        return true;
    }

    public void unregisterFixture(BlockPos pos) {
        if (suspendUnregister) return; // movendo blocos: os metadados serão remapeados, não apagados
        if (fixtures.remove(pos) == null) return;
        patch.remove(pos);
        for (Group g : groups) g.members.remove(pos);
        for (Preset p : presets) p.states.remove(pos);
        setDirty();
    }

    /**
     * Move os metadados (patch, grupos, presets, cues, camadas) de posições antigas para as novas,
     * para que mover/girar fixtures no editor preserve o endereço DMX e o show.
     */
    public void remap(Map<BlockPos, BlockPos> map) {
        java.util.function.UnaryOperator<BlockPos> f = p -> map.getOrDefault(p, p);
        Map<BlockPos, String> nf = new LinkedHashMap<>();
        fixtures.forEach((p, t) -> nf.put(f.apply(p), t));
        fixtures.clear();
        fixtures.putAll(nf);
        Map<BlockPos, Patch> np = new LinkedHashMap<>();
        patch.forEach((p, pa) -> np.put(f.apply(p), pa));
        patch.clear();
        patch.putAll(np);
        for (Group g : groups) {
            List<BlockPos> m = new ArrayList<>();
            for (BlockPos p : g.members) m.add(f.apply(p));
            g.members.clear();
            g.members.addAll(m);
        }
        for (Preset pr : presets) {
            Map<BlockPos, CompoundTag> ns = new LinkedHashMap<>();
            pr.states.forEach((p, t) -> ns.put(f.apply(p), t));
            pr.states.clear();
            pr.states.putAll(ns);
        }
        for (com.stagecraft.timeline.CueList cl : show.cueLists) {
            for (com.stagecraft.timeline.Cue c : cl.cues) {
                Map<BlockPos, CompoundTag> ns = new LinkedHashMap<>();
                c.states.forEach((p, t) -> ns.put(f.apply(p), t));
                c.states.clear();
                c.states.putAll(ns);
                for (com.stagecraft.timeline.LayerSpec ls : c.layers) {
                    List<BlockPos> m = new ArrayList<>();
                    for (BlockPos p : ls.positions) m.add(f.apply(p));
                    ls.positions.clear();
                    ls.positions.addAll(m);
                }
            }
        }
        setDirty();
    }

    // ------------------------------------------------------------ patch DMX
    public int footprint(BlockPos pos) {
        return DmxPersonality.of(FixtureType.fromId(fixtures.get(pos))).footprint();
    }

    private boolean[] occupancy(int universe) {
        boolean[] used = new boolean[515];
        for (Map.Entry<BlockPos, Patch> e : patch.entrySet()) {
            if (e.getValue().universe() != universe) continue;
            int a = e.getValue().address(), fp = footprint(e.getKey());
            for (int k = 0; k < fp && a + k <= 512; k++) used[a + k] = true;
        }
        return used;
    }

    /** Endereça sequencialmente os fixtures ainda sem patch, no primeiro espaço livre. */
    public int autoPatch() {
        int count = 0;
        List<BlockPos> order = new ArrayList<>(fixtures.keySet());
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for (BlockPos pos : order) {
            if (patch.containsKey(pos)) continue;
            int fp = footprint(pos);
            boolean placed = false;
            for (int u = 0; u < UNIVERSES && !placed; u++) {
                boolean[] used = occupancy(u);
                for (int a = 1; a + fp - 1 <= 512 && !placed; a++) {
                    boolean free = true;
                    for (int k = 0; k < fp; k++) {
                        if (used[a + k]) { free = false; a += k; break; } // pula o canal ocupado
                    }
                    if (free) {
                        patch.put(pos, new Patch(u, a));
                        placed = true;
                        count++;
                    }
                }
            }
        }
        if (count > 0) setDirty();
        return count;
    }

    // ------------------------------------------------------------ DMX em tempo de execução
    /** Entrada DMX: grava o canal e atualiza os fixtures endereçados que o cobrem. */
    public void applyChannel(ServerLevel level, int universe, int channel, int value) {
        if (universe < 0 || universe >= UNIVERSES || channel < 1 || channel > 512) return;
        dmxIn[universe][channel - 1] = (byte) value;
        for (Map.Entry<BlockPos, Patch> e : patch.entrySet()) {
            Patch p = e.getValue();
            if (p.universe() != universe) continue;
            FixtureType t = FixtureType.fromId(fixtures.get(e.getKey()));
            if (t == null) continue;
            DmxPersonality per = DmxPersonality.of(t);
            if (channel < p.address() || channel >= p.address() + per.footprint()) continue;
            BlockEntity be = level.hasChunkAt(e.getKey()) ? level.getBlockEntity(e.getKey()) : null;
            if (be instanceof FixtureBlockEntity fe) {
                fe.updateState(s -> per.apply(t, s, dmxIn[universe], p.address()));
            }
        }
    }

    /** Saída DMX do universo: entrada bruta + estado atual de cada fixture endereçado. */
    public byte[] computeOutput(ServerLevel level, int universe) {
        byte[] out = dmxIn[Math.max(0, Math.min(UNIVERSES - 1, universe))].clone();
        for (Map.Entry<BlockPos, Patch> e : patch.entrySet()) {
            if (e.getValue().universe() != universe) continue;
            FixtureType t = FixtureType.fromId(fixtures.get(e.getKey()));
            BlockEntity be = (t != null && level.hasChunkAt(e.getKey())) ? level.getBlockEntity(e.getKey()) : null;
            if (be instanceof FixtureBlockEntity fe) {
                FixtureState st = fe.getState().copy();
                st.dimmer *= blackout ? 0F : grandMaster; // a saída DMX respeita Grand Master e Blackout
                DmxPersonality.of(t).write(t, st, out, e.getValue().address());
            }
        }
        return out;
    }

    public Map<String, Integer> typeCounts() {
        Map<String, Integer> m = new TreeMap<>();
        for (String id : fixtures.values()) m.merge(id, 1, Integer::sum);
        return m;
    }

    // ------------------------------------------------------------ NBT
    @Override
    public CompoundTag save(CompoundTag tag) {
        return write(tag, true);
    }

    /** Versão para enviar aos clientes: sem o conteúdo dos shows salvos (só os nomes). */
    public CompoundTag toSyncTag() {
        return write(new CompoundTag(), false);
    }

    public StageRole roleOf(java.util.UUID id) {
        return StageRole.byOrdinal(roles.getOrDefault(id, 0));
    }

    public void setRole(java.util.UUID id, String name, StageRole role) {
        if (role == StageRole.NONE) {
            roles.remove(id);
        } else {
            roles.put(id, role.ordinal());
            roleNames.put(id, name);
        }
        setDirty();
    }

    /** "nome: papel" de cada jogador com papel atribuído. */
    public List<String> roleLines() {
        List<String> out = new ArrayList<>();
        roles.forEach((id, r) -> out.add(roleNames.getOrDefault(id, id.toString()) + ": " + StageRole.byOrdinal(r).label()));
        return out;
    }

    public List<String> projectNames() {
        return projects.isEmpty() ? clientProjectNames : new ArrayList<>(projects.keySet());
    }

    public List<String> showNames() {
        return savedShows.isEmpty() ? clientShowNames : new ArrayList<>(savedShows.keySet());
    }

    private CompoundTag write(CompoundTag tag, boolean disk) {
        ListTag fx = new ListTag();
        fixtures.forEach((p, t) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("P", p.asLong());
            c.putString("T", t);
            fx.add(c);
        });
        tag.put("Fixtures", fx);
        ListTag pr = new ListTag();
        for (Preset preset : presets) {
            CompoundTag c = new CompoundTag();
            c.putString("N", preset.name);
            ListTag st = new ListTag();
            preset.states.forEach((p, s) -> {
                CompoundTag e = new CompoundTag();
                e.putLong("P", p.asLong());
                e.put("S", s);
                st.add(e);
            });
            c.put("States", st);
            pr.add(c);
        }
        tag.put("Presets", pr);
        tag.put("Show", ShowCodec.write(show));
        tag.putFloat("GM", grandMaster);
        tag.putFloat("BPM", bpm);
        tag.putInt("BeatSrc", beatSource);
        if (disk) {
            ListTag rl = new ListTag();
            roles.forEach((id, r) -> {
                CompoundTag c = new CompoundTag();
                c.putUUID("U", id);
                c.putInt("R", r);
                c.putString("N", roleNames.getOrDefault(id, ""));
                rl.add(c);
            });
            tag.put("Roles", rl);
        }
        tag.putBoolean("BO", blackout);
        ListTag names = new ListTag();
        ListTag saved = new ListTag();
        for (Map.Entry<String, CompoundTag> e : savedShows.entrySet()) {
            names.add(StringTag.valueOf(e.getKey()));
            if (disk) {
                CompoundTag c = new CompoundTag();
                c.putString("N", e.getKey());
                c.put("D", e.getValue());
                saved.add(c);
            }
        }
        tag.put("ShowNames", names);
        if (disk) tag.put("SavedShows", saved);
        ListTag pnames = new ListTag();
        ListTag pdata = new ListTag();
        for (Map.Entry<String, CompoundTag> e : projects.entrySet()) {
            pnames.add(StringTag.valueOf(e.getKey()));
            if (disk) {
                CompoundTag c = new CompoundTag();
                c.putString("N", e.getKey());
                c.put("D", e.getValue());
                pdata.add(c);
            }
        }
        tag.put("ProjectNames", pnames);
        if (disk) tag.put("Projects", pdata);
        writeEditable(tag);
        return tag;
    }

    public static StageData load(CompoundTag tag) {
        StageData d = new StageData();
        for (Tag t : tag.getList("Fixtures", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.fixtures.put(BlockPos.of(c.getLong("P")), c.getString("T"));
        }
        for (Tag t : tag.getList("Presets", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Preset p = new Preset(c.getString("N"));
            for (Tag s : c.getList("States", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) s;
                p.states.put(BlockPos.of(e.getLong("P")), e.getCompound("S"));
            }
            d.presets.add(p);
        }
        d.readEditable(tag);
        d.show = ShowCodec.read(tag.getCompound("Show"), d.fixtures::containsKey);
        float gm = tag.contains("GM") ? tag.getFloat("GM") : 1F;
        d.grandMaster = Float.isFinite(gm) ? Math.max(0F, Math.min(1F, gm)) : 1F;
        d.blackout = tag.getBoolean("BO");
        float bp = tag.contains("BPM") ? tag.getFloat("BPM") : 120F;
        d.bpm = Float.isFinite(bp) ? Math.max(40F, Math.min(240F, bp)) : 120F;
        d.beatSource = tag.getInt("BeatSrc") == 1 ? 1 : 0;
        for (Tag t : tag.getList("Roles", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (d.roles.size() < 256) {
                d.roles.put(c.getUUID("U"), Math.max(0, Math.min(3, c.getInt("R"))));
                d.roleNames.put(c.getUUID("U"), c.getString("N"));
            }
        }
        for (Tag t : tag.getList("SavedShows", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (d.savedShows.size() < 32) d.savedShows.put(clip(c.getString("N")), c.getCompound("D"));
        }
        ListTag names = tag.getList("ShowNames", Tag.TAG_STRING);
        for (int i = 0; i < names.size(); i++) d.clientShowNames.add(names.getString(i));
        for (Tag t : tag.getList("Projects", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (d.projects.size() < 32) d.projects.put(clip(c.getString("N")), c.getCompound("D"));
        }
        ListTag pn = tag.getList("ProjectNames", Tag.TAG_STRING);
        for (int i = 0; i < pn.size(); i++) d.clientProjectNames.add(pn.getString(i));
        return d;
    }

    /** Parte editável pelo cliente: grupos, patch e cores. */
    public void writeEditable(CompoundTag tag) {
        ListTag gs = new ListTag();
        for (Group g : groups) {
            CompoundTag c = new CompoundTag();
            c.putString("N", g.name);
            c.putLongArray("M", g.members.stream().mapToLong(BlockPos::asLong).toArray());
            gs.add(c);
        }
        tag.put("Groups", gs);
        ListTag ps = new ListTag();
        patch.forEach((p, pa) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("P", p.asLong());
            c.putInt("U", pa.universe());
            c.putInt("A", pa.address());
            ps.add(c);
        });
        tag.put("Patch", ps);
        tag.putIntArray("Fav", favorites.stream().mapToInt(Integer::intValue).toArray());
        tag.putIntArray("Hist", history.stream().mapToInt(Integer::intValue).toArray());
    }

    /** Lê e VALIDA a parte editável (usada no disco e nos pacotes vindos de clientes). */
    public void readEditable(CompoundTag tag) {
        groups.clear();
        patch.clear();
        favorites.clear();
        history.clear();
        for (Tag t : tag.getList("Groups", Tag.TAG_COMPOUND)) {
            if (groups.size() >= 64) break;
            CompoundTag c = (CompoundTag) t;
            Group g = new Group(clip(c.getString("N")));
            for (long l : c.getLongArray("M")) {
                BlockPos p = BlockPos.of(l);
                if (fixtures.containsKey(p)) g.members.add(p);
            }
            groups.add(g);
        }
        for (Tag t : tag.getList("Patch", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BlockPos p = BlockPos.of(c.getLong("P"));
            if (!fixtures.containsKey(p)) continue;
            int u = Math.max(0, Math.min(UNIVERSES - 1, c.getInt("U")));
            int a = Math.max(1, Math.min(512 - footprint(p) + 1, c.getInt("A")));
            patch.put(p, new Patch(u, a));
        }
        for (int v : tag.getIntArray("Fav")) if (favorites.size() < 8) favorites.add(v & 0xFFFFFF);
        for (int v : tag.getIntArray("Hist")) if (history.size() < 8) history.add(v & 0xFFFFFF);
        setDirty();
    }

    private static String clip(String s) {
        return s.length() > 32 ? s.substring(0, 32) : s;
    }
}
