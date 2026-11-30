package com.stagecraft.equipment;

import com.stagecraft.configuration.StageCraftConfig;
import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.core.registry.ModBlockEntities;
import com.stagecraft.lighting.BeamTracer;
import com.stagecraft.lighting.FixtureKinematics;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.lighting.FogField;
import com.stagecraft.lighting.MasterOutput;
import com.stagecraft.lighting.ViewHint;
import com.stagecraft.lighting.RayPattern;
import com.stagecraft.rendering.FixtureGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Consumer;

public class FixtureBlockEntity extends BlockEntity {
    private static final BeamTracer.Hit[] NO_HITS = new BeamTracer.Hit[0];

    private final FixtureType type;
    private final FixtureState fixture;

    // ---- só cliente: posição visual atual e resultado óptico ----
    public float curPan, curTilt, prevPan, prevTilt;
    private boolean visualInit = false;
    public BeamTracer.Hit[] hits = NO_HITS;  // um por raio (ver RayPattern)
    public RayPattern pattern;
    public float fog;                        // 0..1, suavizado
    private float fogTarget;
    private int traceCooldown, lastSig = -1;

    public FixtureBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.FIXTURE.get(), pos, blockState);
        this.type = ((FixtureBlock) blockState.getBlock()).getType();
        this.fixture = new FixtureState(type);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // fixtures colocados antes da controladora existir entram no registro ao carregar
        if (level instanceof ServerLevel sl) {
            StageData d = StageData.get(sl);
            if (d.registerFixture(worldPosition, type.id()) && !d.quiet) StageOps.sync(sl);
        }
    }

    public FixtureType getFixtureType() { return type; }
    public FixtureState getState() { return fixture; }

    /** Altera o estado (use no servidor) e sincroniza com os clientes. */
    public void updateState(Consumer<FixtureState> change) {
        CompoundTag before = new CompoundTag();
        fixture.save(before);
        change.accept(fixture);
        fixture.clamp();
        CompoundTag after = new CompoundTag();
        fixture.save(after);
        if (after.equals(before)) return; // nada mudou: sem pacote de rede (importante com animações a 20 Hz)
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState bs, FixtureBlockEntity be) {
        FixtureState s = be.fixture;
        if (!be.visualInit) { // ao carregar, já aparece na posição certa
            be.curPan = s.pan;
            be.curTilt = s.tilt;
            be.visualInit = true;
        }
        be.prevPan = be.curPan;
        be.prevTilt = be.curTilt;
        be.curPan = approach(be.curPan, s.pan, s.speed);
        be.curTilt = approach(be.curTilt, s.tilt, s.speed);
        be.updateOptics(level);
    }

    private static float approach(float cur, float target, float step) {
        float d = target - cur;
        if (Math.abs(d) <= step) return target;
        return cur + Math.signum(d) * step;
    }

    /**
     * Refaz o traçado dos raios quando o fixture se move (todo tick) ou a cada 10 ticks
     * (o mundo pode ter mudado). Parado e sem mudança: custo zero.
     */
    private void updateOptics(Level level) {
        fog += (fogTarget - fog) * 0.08F;
        if (type.style() == FixtureType.BeamStyle.NONE || fixture.dimmer * MasterOutput.factor() < 0.01F) {
            hits = NO_HITS;
            pattern = null;
            return;
        }
        // Atualização inteligente: fixtures longe de qualquer jogador (e sem o editor aberto) não traçam raios.
        if (!ViewHint.forceFull && !level.hasNearbyAlivePlayer(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D, StageCraftConfig.CLIENT.maxDistance.get())) {
            hits = NO_HITS;
            pattern = null;
            return;
        }
        RayPattern pat = RayPattern.of(type, fixture);
        boolean moving = Math.abs(curPan - prevPan) > 0.001F || Math.abs(curTilt - prevTilt) > 0.001F;
        int sig = fixture.prism * 100000 + Math.round(fixture.zoom * 10F);
        if (!moving && traceCooldown-- > 0 && sig == lastSig && hits.length == pat.count) {
            pattern = pat;
            return;
        }
        traceCooldown = 10;
        lastSig = sig;
        pattern = pat;

        FixtureGeometry.Geometry g = FixtureGeometry.get(type.id());
        if (g == null) {
            hits = NO_HITS;
            return;
        }
        BlockState bs = getBlockState();
        Direction facing = bs.getValue(FixtureBlock.FACING);
        boolean hanging = bs.getValue(FixtureBlock.HANGING);
        Matrix4f m = FixtureKinematics.chain(facing, hanging, type.hasPan() ? curPan : 0F, curTilt, g.pivot());
        Vector3f o = m.transformPosition(g.beam()[0] / 16F, g.beam()[1] / 16F, g.beam()[2] / 16F, new Vector3f());
        Vec3 origin = new Vec3(worldPosition.getX() + o.x, worldPosition.getY() + o.y, worldPosition.getZ() + o.z);
        double maxLen = StageCraftConfig.CLIENT.beamLength.get() * type.lengthScale();

        BeamTracer.Hit[] result = new BeamTracer.Hit[pat.count];
        for (int i = 0; i < pat.count; i++) {
            Matrix4f ri = new Matrix4f(m)
                    .rotateY((float) Math.toRadians(pat.az[i]))
                    .rotateZ((float) Math.toRadians(pat.off[i]));
            Vector3f d = ri.transformDirection(0F, 1F, 0F, new Vector3f()).normalize();
            result[i] = BeamTracer.trace(level, worldPosition, origin, new Vec3(d.x, d.y, d.z), maxLen);
        }
        hits = result;
        fogTarget = FogField.density(level, origin);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        fixture.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fixture.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    /** Sem isso o feixe sumiria quando o bloco sai da tela. */
    @Override
    public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(40); }
}
