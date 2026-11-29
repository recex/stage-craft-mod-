package com.stagecraft.controller;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.stagecraft.ai.AiOps;
import com.stagecraft.ai.LightStyle;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.EffectType;
import com.stagecraft.core.StageCraft;
import com.stagecraft.timeline.ShowEngine;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.lighting.FixtureState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Comandos de controle e teste (a mesma lógica da controladora):
 * /stagecraft dmx <universo 1-16> <canal> <valor> · /stagecraft patch auto
 * /stagecraft pan|tilt|dimmer|zoom|speed|strobe|gobo|spin|prism|frost|iris|focus <pos> <valor>   e   /stagecraft color <pos> <r> <g> <b>
 */
@Mod.EventBusSubscriber(modid = StageCraft.MODID)
public final class StageCommand {
    private StageCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("stagecraft")
                .requires(src -> src.hasPermission(2))
                .then(floatCmd("pan", -270F, 270F, (s, v) -> s.pan = v))
                .then(floatCmd("tilt", 0F, 270F, (s, v) -> s.tilt = v))
                .then(floatCmd("dimmer", 0F, 1F, (s, v) -> s.dimmer = v))
                .then(floatCmd("zoom", 1.5F, 60F, (s, v) -> s.zoom = v))
                .then(floatCmd("speed", 0.5F, 90F, (s, v) -> s.speed = v))
                .then(floatCmd("strobe", 0F, 25F, (s, v) -> s.strobe = v))
                .then(intCmd("gobo", 0, 7, (s, v) -> s.gobo = v))
                .then(floatCmd("spin", -180F, 180F, (s, v) -> s.goboSpin = v))
                .then(intCmd("prism", 0, 5, (s, v) -> s.prism = v))
                .then(floatCmd("frost", 0F, 1F, (s, v) -> s.frost = v))
                .then(floatCmd("iris", 0F, 1F, (s, v) -> s.iris = v))
                .then(floatCmd("focus", 0F, 1F, (s, v) -> s.focus = v))
                .then(Commands.literal("project")
                        .then(Commands.literal("export").then(Commands.argument("name", StringArgumentType.string())
                                .executes(StageCommand::exportProject)))
                        .then(Commands.literal("import").then(Commands.argument("name", StringArgumentType.string())
                                .executes(StageCommand::importProject))))
                .then(Commands.literal("bpm")
                        .then(Commands.literal("tap").executes(c -> {
                            ServerLevel l = c.getSource().getLevel();
                            ShowEngine.of(l).tap(l); // pode ser acionado por command block/redstone
                            return 1;
                        }))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(40F, 240F)).executes(c -> {
                            ServerLevel l = c.getSource().getLevel();
                            ShowEngine.of(l).setBpm(l, FloatArgumentType.getFloat(c, "value"));
                            return 1;
                        })))
                .then(Commands.literal("beatsource")
                        .then(Commands.literal("manual").executes(c -> setBeatSource(c, 0)))
                        .then(Commands.literal("notes").executes(c -> setBeatSource(c, 1))))
                .then(Commands.literal("role")
                        .requires(src -> src.hasPermission(3))
                        .then(Commands.literal("list").executes(c -> {
                            List<String> lines = StageData.get(c.getSource().getServer().overworld()).roleLines();
                            c.getSource().sendSuccess(() -> Component.literal(lines.isEmpty() ? "Nenhum papel atribuído."
                                    : String.join("\n", lines)), false);
                            return lines.size();
                        }))
                        .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                .then(Commands.argument("role", StringArgumentType.word()).executes(c -> {
                                    var target = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player");
                                    StageRole r = StageRole.parse(StringArgumentType.getString(c, "role"));
                                    StageData.get(c.getSource().getServer().overworld())
                                            .setRole(target.getUUID(), target.getGameProfile().getName(), r);
                                    StagePermissions.sendRole(target);
                                    c.getSource().sendSuccess(() -> Component.literal(target.getGameProfile().getName() + " agora é: " + r.label()
                                            + " (none, operator, designer, admin)"), true);
                                    return 1;
                                }))))
                .then(Commands.literal("ai").then(Commands.literal("generate")
                        .then(Commands.argument("style", StringArgumentType.word())
                                .then(Commands.argument("exec", IntegerArgumentType.integer(1, 8)).executes(c -> {
                                    LightStyle st = null;
                                    String want = StringArgumentType.getString(c, "style");
                                    for (LightStyle x : LightStyle.values()) if (x.name().equalsIgnoreCase(want)) st = x;
                                    if (st == null) {
                                        StringBuilder sb = new StringBuilder();
                                        for (LightStyle x : LightStyle.values()) sb.append(x.name().toLowerCase(Locale.ROOT)).append(' ');
                                        c.getSource().sendFailure(Component.literal("Estilo inválido. Use: " + sb.toString().trim()));
                                        return 0;
                                    }
                                    ServerLevel l = c.getSource().getLevel();
                                    String msg = AiOps.generate(l, st, IntegerArgumentType.getInteger(c, "exec") - 1,
                                            l.getRandom().nextInt(1 << 24), List.of());
                                    c.getSource().sendSuccess(() -> Component.literal(msg), false);
                                    return 1;
                                })))))
                .then(Commands.literal("master").then(Commands.argument("value", FloatArgumentType.floatArg(0F, 1F))
                        .executes(c -> {
                            ServerLevel l = c.getSource().getLevel();
                            StageData d = StageData.get(l);
                            d.grandMaster = FloatArgumentType.getFloat(c, "value");
                            d.setDirty();
                            ShowEngine.broadcastStatus(l);
                            return 1;
                        })))
                .then(Commands.literal("blackout").then(Commands.argument("on", BoolArgumentType.bool())
                        .executes(c -> {
                            ServerLevel l = c.getSource().getLevel();
                            StageData d = StageData.get(l);
                            d.blackout = BoolArgumentType.getBool(c, "on");
                            d.setDirty();
                            ShowEngine.broadcastStatus(l);
                            return 1;
                        })))
                .then(Commands.literal("cue")
                        .then(cueCmd("go", (l, e, i) -> e.go(l, i)))
                        .then(cueCmd("back", (l, e, i) -> e.back(l, i)))
                        .then(cueCmd("pause", (l, e, i) -> e.pause(i)))
                        .then(cueCmd("stop", (l, e, i) -> e.stop(i)))
                        .then(cueCmd("release", (l, e, i) -> e.release(l, i))))
                .then(Commands.literal("play")
                        .then(Commands.literal("stop").executes(c -> {
                            ServerLevel l = c.getSource().getLevel();
                            ShowEngine.of(l).release(l, ShowEngine.PREVIEW);
                            return 1;
                        }))
                        .then(Commands.literal("effect").then(Commands.argument("effect", StringArgumentType.word())
                                .then(Commands.argument("group", StringArgumentType.string()).executes(StageCommand::playEffect))))
                        .then(Commands.literal("anim").then(Commands.argument("name", StringArgumentType.string())
                                .then(Commands.argument("group", StringArgumentType.string()).executes(StageCommand::playAnim)))))
                .then(Commands.literal("dmx")
                        .then(Commands.argument("universe", IntegerArgumentType.integer(1, StageData.UNIVERSES))
                                .then(Commands.argument("channel", IntegerArgumentType.integer(1, 512))
                                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 255))
                                                .executes(c -> {
                                                    ServerLevel lvl = c.getSource().getLevel();
                                                    StageData.get(lvl).applyChannel(lvl,
                                                            IntegerArgumentType.getInteger(c, "universe") - 1,
                                                            IntegerArgumentType.getInteger(c, "channel"),
                                                            IntegerArgumentType.getInteger(c, "value"));
                                                    return 1;
                                                })))))
                .then(Commands.literal("patch").then(Commands.literal("auto").executes(c -> {
                    ServerLevel lvl = c.getSource().getLevel();
                    int n = StageData.get(lvl).autoPatch();
                    StageOps.sync(lvl);
                    c.getSource().sendSuccess(() -> Component.literal("Patch automático: " + n + " fixture(s)."), false);
                    return n;
                })))
                .then(Commands.literal("cmy")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("c", IntegerArgumentType.integer(0, 255))
                                        .then(Commands.argument("m", IntegerArgumentType.integer(0, 255))
                                                .then(Commands.argument("y", IntegerArgumentType.integer(0, 255))
                                                        .executes(c -> apply(c, s -> { // mistura subtrativa
                                                            s.red = 255 - IntegerArgumentType.getInteger(c, "c");
                                                            s.green = 255 - IntegerArgumentType.getInteger(c, "m");
                                                            s.blue = 255 - IntegerArgumentType.getInteger(c, "y");
                                                        })))))))
                .then(Commands.literal("color")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("r", IntegerArgumentType.integer(0, 255))
                                        .then(Commands.argument("g", IntegerArgumentType.integer(0, 255))
                                                .then(Commands.argument("b", IntegerArgumentType.integer(0, 255))
                                                        .executes(c -> apply(c, s -> {
                                                            s.red = IntegerArgumentType.getInteger(c, "r");
                                                            s.green = IntegerArgumentType.getInteger(c, "g");
                                                            s.blue = IntegerArgumentType.getInteger(c, "b");
                                                        }))))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> floatCmd(String name, float min, float max,
                                                                       BiConsumer<FixtureState, Float> setter) {
        return Commands.literal(name).then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("value", FloatArgumentType.floatArg(min, max))
                        .executes(c -> apply(c, s -> setter.accept(s, FloatArgumentType.getFloat(c, "value"))))));
    }

    private static Path projectFile(String name) {
        String safe = name.replaceAll("[^a-zA-Z0-9_-]", "_");
        return FMLPaths.GAMEDIR.get().resolve("stagecraft").resolve("projects").resolve(safe + ".json");
    }

    /** /stagecraft project export <nome>: grava o projeto como JSON legível. */
    private static int exportProject(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "name");
        CompoundTag tag = StageData.get(c.getSource().getLevel()).projects.get(name);
        if (tag == null) {
            c.getSource().sendFailure(Component.literal("Projeto não encontrado: " + name));
            return 0;
        }
        try {
            JsonElement json = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
            Path f = projectFile(name);
            Files.createDirectories(f.getParent());
            Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(json), StandardCharsets.UTF_8);
            c.getSource().sendSuccess(() -> Component.literal("Exportado para " + f), false);
            return 1;
        } catch (IOException | RuntimeException e) {
            c.getSource().sendFailure(Component.literal("Falha ao exportar: " + e.getMessage()));
            return 0;
        }
    }

    /** /stagecraft project import <nome>: lê stagecraft/projects/<nome>.json (os blocos são validados ao colar). */
    private static int importProject(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "name");
        Path f = projectFile(name);
        try {
            Tag t = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)));
            if (!(t instanceof CompoundTag ct) || ct.getList("Blocks", Tag.TAG_COMPOUND).isEmpty()
                    || ct.getList("Blocks", Tag.TAG_COMPOUND).size() > 4096) {
                c.getSource().sendFailure(Component.literal("Arquivo inválido (precisa de 1 a 4096 blocos)."));
                return 0;
            }
            ServerLevel l = c.getSource().getLevel();
            StageData d = StageData.get(l);
            if (!d.projects.containsKey(name) && d.projects.size() >= 32) {
                c.getSource().sendFailure(Component.literal("Máximo de 32 projetos."));
                return 0;
            }
            d.projects.put(name.length() > 32 ? name.substring(0, 32) : name, ct);
            d.setDirty();
            StageOps.sync(l);
            c.getSource().sendSuccess(() -> Component.literal("Projeto importado: " + name), false);
            return 1;
        } catch (IOException | RuntimeException e) {
            c.getSource().sendFailure(Component.literal("Falha ao importar: " + e.getMessage()));
            return 0;
        }
    }

    private static int setBeatSource(CommandContext<CommandSourceStack> c, int src) {
        ServerLevel l = c.getSource().getLevel();
        StageData d = StageData.get(l);
        d.beatSource = src;
        d.setDirty();
        ShowEngine.broadcastStatus(l);
        c.getSource().sendSuccess(() -> Component.literal(src == 1 ? "Batida: note blocks de bumbo." : "Batida: manual/tap."), false);
        return 1;
    }

    private interface CueAction {
        void run(ServerLevel level, ShowEngine engine, int exec);
    }

    /** /stagecraft cue <acao> <executor 1-8> */
    private static LiteralArgumentBuilder<CommandSourceStack> cueCmd(String name, CueAction action) {
        return Commands.literal(name).then(Commands.argument("exec", IntegerArgumentType.integer(1, 8))
                .executes(c -> {
                    ServerLevel l = c.getSource().getLevel();
                    action.run(l, ShowEngine.of(l), IntegerArgumentType.getInteger(c, "exec") - 1);
                    return 1;
                }));
    }

    private static List<BlockPos> groupMembers(CommandContext<CommandSourceStack> c) {
        StageData d = StageData.get(c.getSource().getLevel());
        String g = StringArgumentType.getString(c, "group");
        for (StageData.Group grp : d.groups) {
            if (grp.name.equalsIgnoreCase(g)) return new ArrayList<>(grp.members);
        }
        c.getSource().sendFailure(Component.literal("Grupo não encontrado: " + g));
        return null;
    }

    private static int playEffect(CommandContext<CommandSourceStack> c) {
        EffectType type;
        try {
            type = EffectType.valueOf(StringArgumentType.getString(c, "effect").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            StringBuilder sb = new StringBuilder();
            for (EffectType t : EffectType.values()) sb.append(t.name().toLowerCase(Locale.ROOT)).append(' ');
            c.getSource().sendFailure(Component.literal("Efeito inválido. Use: " + sb.toString().trim()));
            return 0;
        }
        List<BlockPos> members = groupMembers(c);
        if (members == null) return 0;
        ServerLevel l = c.getSource().getLevel();
        ShowEngine.of(l).playEffect(l, new EffectConfig(type), members, false);
        return 1;
    }

    private static int playAnim(CommandContext<CommandSourceStack> c) {
        List<BlockPos> members = groupMembers(c);
        if (members == null) return 0;
        ServerLevel l = c.getSource().getLevel();
        String name = StringArgumentType.getString(c, "name");
        if (StageData.get(l).show.findAnimation(name) == null) {
            c.getSource().sendFailure(Component.literal("Animação não encontrada: " + name));
            return 0;
        }
        ShowEngine.of(l).playAnimation(l, name, members, 1F, false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> intCmd(String name, int min, int max,
                                                                     BiConsumer<FixtureState, Integer> setter) {
        return Commands.literal(name).then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("value", IntegerArgumentType.integer(min, max))
                        .executes(c -> apply(c, s -> setter.accept(s, IntegerArgumentType.getInteger(c, "value"))))));
    }

    private static int apply(CommandContext<CommandSourceStack> c, Consumer<FixtureState> change)
            throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        BlockEntity be = c.getSource().getLevel().getBlockEntity(pos);
        if (!(be instanceof FixtureBlockEntity head)) {
            c.getSource().sendFailure(Component.literal("Não há um fixture STAGECRAFT nessa posição."));
            return 0;
        }
        head.updateState(change);
        return 1;
    }
}
