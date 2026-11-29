package com.stagecraft.configuration;

import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/** Configurações de qualidade/desempenho (lado cliente). */
public final class StageCraftConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final Server SERVER;

    static {
        Pair<Client, ForgeConfigSpec> pair = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = pair.getLeft();
        CLIENT_SPEC = pair.getRight();
        Pair<Server, ForgeConfigSpec> sp = new ForgeConfigSpec.Builder().configure(Server::new);
        SERVER = sp.getLeft();
        SERVER_SPEC = sp.getRight();
    }

    public static final class Server {
        public final ForgeConfigSpec.BooleanValue creativeIsAdmin;

        Server(ForgeConfigSpec.Builder b) {
            b.push("permissions");
            creativeIsAdmin = b.comment("Jogadores em modo criativo têm acesso total à mesa e ao editor. Desligue em servidores públicos "
                    + "e conceda papéis com /stagecraft role.").define("creativeIsAdmin", true);
            b.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.IntValue beamSegments;
        public final ForgeConfigSpec.IntValue beamLayers;
        public final ForgeConfigSpec.DoubleValue beamLength;
        public final ForgeConfigSpec.BooleanValue lightPools, fogBoost, lensHalo;
        public final ForgeConfigSpec.EnumValue<GraphicsPreset> preset;
        public final ForgeConfigSpec.IntValue maxBeams, lodDistance, maxDistance;
        public final ForgeConfigSpec.DoubleValue particleScale;

        Client(ForgeConfigSpec.Builder b) {
            b.push("rendering");
            beamSegments = b.comment("Lados do cone do feixe (mais = mais redondo, mais pesado)")
                    .defineInRange("beamSegments", 16, 6, 48);
            beamLayers = b.comment("Camadas de cone sobrepostas (mais = feixe mais volumétrico)")
                    .defineInRange("beamLayers", 3, 1, 5);
            beamLength = b.comment("Comprimento máximo do feixe em blocos")
                    .defineInRange("beamLength", 14.0D, 2.0D, 48.0D);
            lightPools = b.comment("Projeta a luz (e os gobos) nas superfícies atingidas pelo feixe")
                    .define("lightPools", true);
            fogBoost = b.comment("Feixes ficam bem mais visíveis perto de máquinas de fumaça/haze ligadas")
                    .define("fogBoost", true);
            lensHalo = b.comment("Brilho (halo) ao redor da lente")
                    .define("lensHalo", true);
            preset = b.comment("Última predefinição gráfica escolhida (a mesa tem um botão para trocar)")
                    .defineEnum("preset", GraphicsPreset.HIGH);
            maxBeams = b.comment("Máximo de fixtures com feixe desenhado ao mesmo tempo (os mais próximos têm prioridade)")
                    .defineInRange("maxBeams", 64, 4, 512);
            lodDistance = b.comment("A partir daqui os feixes usam menos camadas/lados (nível de detalhe)")
                    .defineInRange("lodDistance", 48, 8, 128);
            maxDistance = b.comment("Além disso não se desenha feixe, poça nem halo (e o servidor/cliente nem traçam o raio)")
                    .defineInRange("maxDistance", 96, 16, 256);
            particleScale = b.comment("Multiplicador das partículas de fumaça/haze (0 desliga)")
                    .defineInRange("particleScale", 1.0D, 0.0D, 1.0D);
            b.pop();
        }
    }

    private StageCraftConfig() {}
}
