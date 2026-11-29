package com.stagecraft.stage_editor;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Câmera orbital do editor. Usa uma entidade invisível (só no cliente, fora do mundo) como "olho":
 * o jogo renderiza a partir dela. Posição = pivô - direção * distância. yaw/pitch seguem a convenção do Minecraft
 * (yaw 0 = olhando para o sul, 180 = norte; pitch positivo = olhando para baixo).
 */
public final class StageCamera {
    public enum View { FRONT, SIDE, TOP, FREE, STAGE }

    public static Vec3 pivot = Vec3.ZERO;
    public static float yaw = 180F, pitch = 35F;
    public static double distance = 14D;

    private static ArmorStand entity;
    private static Entity savedEntity;
    private static CameraType savedType;

    private StageCamera() {}

    public static boolean active() { return entity != null; }

    public static void enter() {
        Minecraft mc = Minecraft.getInstance();
        if (entity != null || mc.level == null || mc.player == null) return;
        savedEntity = mc.getCameraEntity();
        savedType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON); // em 3ª pessoa o jogo afastaria a câmera sozinho
        entity = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        entity.setInvisible(true);
        entity.setNoGravity(true);
        entity.noPhysics = true;
        pivot = mc.player.position().add(0D, 1D, 0D);
        yaw = mc.player.getYRot();
        pitch = 35F;
        distance = 10D;
        mc.setCameraEntity(entity);
        com.stagecraft.lighting.ViewHint.forceFull = true;
        apply();
    }

    public static void exit() {
        Minecraft mc = Minecraft.getInstance();
        if (entity == null) return;
        mc.setCameraEntity(savedEntity != null ? savedEntity : mc.player);
        if (savedType != null) mc.options.setCameraType(savedType);
        com.stagecraft.lighting.ViewHint.forceFull = false;
        entity = null;
        savedEntity = null;
    }

    /** Descarta o estado sem mexer no jogo (ex.: ao sair do mundo com o editor aberto). */
    public static void reset() {
        com.stagecraft.lighting.ViewHint.forceFull = false;
        entity = null;
        savedEntity = null;
    }

    /** Chamar todo frame: leva a entidade-câmera para a posição/rotação atuais. */
    public static void apply() {
        if (entity == null) return;
        pitch = Mth.clamp(pitch, -89.9F, 90F);
        Vec3 p = position();
        entity.moveTo(p.x, p.y - entity.getEyeHeight(), p.z, yaw, pitch);
    }

    public static Vec3 look() { return Vec3.directionFromRotation(pitch, yaw); }

    public static Vec3 position() { return pivot.subtract(look().scale(distance)); }

    public static Vec3 right() {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.cos(r), 0D, -Math.sin(r));
    }

    public static Vec3 up() { return right().cross(look()); }

    /** Frente na horizontal (usada para deslocar o pivô com o teclado/botões). */
    public static Vec3 forwardFlat() {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0D, Math.cos(r));
    }

    private static double tanHalfFov() {
        return Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get()) / 2D);
    }

    /** Direção do raio que passa pelo ponto (mx,my) da tela (coordenadas da GUI). */
    public static Vec3 rayDir(double mx, double my, int w, int h) {
        double t = tanHalfFov(), aspect = (double) w / h;
        double nx = (mx / w) * 2D - 1D, ny = 1D - (my / h) * 2D;
        return look().add(right().scale(nx * t * aspect)).add(up().scale(ny * t)).normalize();
    }

    /** Projeta um ponto do mundo para a tela; null se estiver atrás da câmera. */
    public static double[] project(Vec3 p, int w, int h) {
        Vec3 rel = p.subtract(position());
        double z = rel.dot(look());
        if (z < 0.05D) return null;
        double t = tanHalfFov(), aspect = (double) w / h;
        double x = rel.dot(right()) / (z * t * aspect), y = rel.dot(up()) / (z * t);
        return new double[]{(x + 1D) / 2D * w, (1D - y) / 2D * h};
    }

    public static void focus(Vec3 center, double extent) {
        pivot = center;
        distance = Math.max(8D, extent * 1.6D + 4D);
    }

    public static void setView(View v, Vec3 center, double extent) {
        switch (v) {
            case FRONT -> { yaw = 180F; pitch = 0F; focus(center, extent); }
            case SIDE -> { yaw = 270F; pitch = 0F; focus(center, extent); }
            case TOP -> { yaw = 180F; pitch = 90F; focus(center, extent); }
            case STAGE -> { // ponto de vista da plateia
                yaw = 180F;
                pitch = 12F;
                pivot = center;
                distance = Math.max(8D, extent * 1.8D + 6D);
            }
            case FREE -> { }
        }
    }
}
