package uz.fasllar.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import uz.fasllar.Fasllar;
import uz.fasllar.Season;
import uz.fasllar.Shelter;

@Mod.EventBusSubscriber(modid = Fasllar.ID, value = Dist.CLIENT)
public class ClientEvents {
    private record Print(double x, double y, double z, long born) {}

    private static final int MAX_PRINTS = 80;
    private static final int PRINT_LIFE = 600;
    private static final ArrayDeque<Print> PRINTS = new ArrayDeque<>();
    private static Season shown;
    private static Vec3 lastStep = Vec3.ZERO;
    private static boolean leftFoot;
    private static int ticks;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            PRINTS.clear();
            shown = null;
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        if (shown != Season.current) {
            shown = Season.current;
            mc.levelRenderer.allChanged(); // barg va o't ranglarini yangilash
        }
        if (level.dimension() != Level.OVERWORLD) {
            PRINTS.clear();
            return;
        }
        for (Player p : level.players()) snowOnBody(level, p);
        footprints(level, me);
        sounds(level, me);
        particles(level, me);
        blizzard(level, me);
    }

    private static void snowOnBody(ClientLevel level, Player p) {
        SnowCover s = SnowCover.of(p);
        BlockPos head = BlockPos.containing(p.getX(), p.getEyeY() + 0.5, p.getZ());
        boolean snowing = Season.current == Season.QISH && level.isRaining()
                && level.canSeeSky(head)
                && level.getBiome(head).value().hasPrecipitation()
                && !p.getMainHandItem().is(Fasllar.SOYABON.get())
                && !p.getOffhandItem().is(Fasllar.SOYABON.get());
        if (!snowing) {
            // Uyda tez eriydi, sovuqda sekin to'kiladi
            float melt = Shelter.hasRoof(level, p.blockPosition()) || Season.current != Season.QISH
                    ? -0.004f : -0.0005f;
            s.top = SnowCover.step(s.top, melt);
            s.front = SnowCover.step(s.front, melt);
            s.back = SnowCover.step(s.back, melt);
            s.left = SnowCover.step(s.left, melt);
            s.right = SnowCover.step(s.right, melt);
            return;
        }
        double yaw = Math.toRadians(p.yBodyRot);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // qarayotgan tomon
        double rx = -fz, rz = fx;                       // o'ng tomon
        // Shamol qayerdan esayotgani
        double fromX = -Season.windX, fromZ = -Season.windZ;
        float front = (float) (fromX * fx + fromZ * fz);
        float right = (float) (fromX * rx + fromZ * rz);
        float rate = 0.001f + 0.002f * Season.windPower;
        s.top = SnowCover.step(s.top, 0.0015f);
        s.front = SnowCover.step(s.front, rate * Math.max(0, front));
        s.back = SnowCover.step(s.back, rate * Math.max(0, -front));
        s.right = SnowCover.step(s.right, rate * Math.max(0, right));
        s.left = SnowCover.step(s.left, rate * Math.max(0, -right));
    }

    private static void footprints(ClientLevel level, LocalPlayer me) {
        while (!PRINTS.isEmpty() && level.getGameTime() - PRINTS.peekFirst().born() > PRINT_LIFE) {
            PRINTS.removeFirst();
        }
        if (!me.onGround() || me.position().distanceTo(lastStep) < 0.7) return;
        lastStep = me.position();
        BlockPos pos = me.blockPosition();
        if (!level.getBlockState(pos).is(Blocks.SNOW)) pos = pos.below();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.SNOW)) return;
        double y = pos.getY() + state.getValue(SnowLayerBlock.LAYERS) / 8.0 + 0.005;
        double yaw = Math.toRadians(me.yBodyRot);
        double side = leftFoot ? 0.15 : -0.15;
        leftFoot = !leftFoot;
        PRINTS.addLast(new Print(me.getX() + Math.cos(yaw) * side, y, me.getZ() + Math.sin(yaw) * side,
                level.getGameTime()));
        if (PRINTS.size() > MAX_PRINTS) PRINTS.removeFirst();
    }

    private static void sounds(ClientLevel level, LocalPlayer me) {
        RandomSource r = level.random;
        BlockPos pos = me.blockPosition().above();
        boolean indoors = Shelter.hasRoof(level, pos);
        if (ticks % 160 == 0 && Season.windPower > 0.25f) {
            float volume = Season.windPower * (indoors ? 0.04f : 0.15f);
            level.playLocalSound(me.getX() - Season.windX * 6, me.getY() + 2, me.getZ() - Season.windZ * 6,
                    SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, volume, 0.6f, false);
        }
        if (ticks % 4 != 0) return;
        for (int i = 0; i < 12; i++) {
            BlockPos p = pos.offset(r.nextInt(13) - 6, r.nextInt(5) - 2, r.nextInt(13) - 6);
            BlockState state = level.getBlockState(p);
            boolean glass = state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
            if (indoors && level.isRaining() && Season.current != Season.QISH && glass) {
                // Yomg'irning oynaga urilishi
                level.playLocalSound(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.WEATHER,
                        0.6f, 1.2f + r.nextFloat() * 0.6f, false);
                return;
            }
            if (!level.getFluidState(p).isEmpty() && !level.getFluidState(p).isSource() && r.nextInt(6) == 0) {
                level.playLocalSound(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                        SoundEvents.WATER_AMBIENT, SoundSource.AMBIENT, 0.5f, 0.9f + r.nextFloat() * 0.2f, false);
                return;
            }
        }
    }

    private static void particles(ClientLevel level, LocalPlayer me) {
        RandomSource r = level.random;
        double vx = Season.windX * Season.windPower * 0.3;
        double vz = Season.windZ * Season.windPower * 0.3;
        for (int i = 0; i < 3; i++) {
            double x = me.getX() + r.nextInt(25) - 12;
            double y = me.getY() + r.nextInt(10) - 1;
            double z = me.getZ() + r.nextInt(25) - 12;
            BlockPos p = BlockPos.containing(x, y, z);
            if (Season.current == Season.QISH && level.isRaining() && level.canSeeSky(p)
                    && level.getBlockState(p).isAir()) {
                level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, vx, -0.05, vz);
            } else if (Season.current == Season.KUZ && ticks % 4 == 0
                    && level.getBlockState(p).is(BlockTags.LEAVES) && level.getBlockState(p.below()).isAir()) {
                level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST,
                        Blocks.ORANGE_TERRACOTTA.defaultBlockState()), x, p.getY() - 0.05, z, vx, 0, vz);
            }
        }
    }

    /** Uzoqdagi qor parchalari: o'yinchi bilan birga yuradi (80 blokgacha). */
    private static void blizzard(ClientLevel level, LocalPlayer me) {
        if (Season.current != Season.QISH || !level.isRaining()) return;
        RandomSource r = level.random;
        double vx = Season.windX * (0.05 + Season.windPower * 0.5);
        double vz = Season.windZ * (0.05 + Season.windPower * 0.5);
        for (int i = 0; i < 40; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            // Yaqinda zichroq, uzoqda siyrakroq
            double distance = i < 20 ? 3 + r.nextDouble() * 20 : 20 + r.nextDouble() * 65;
            double x = me.getX() + Math.cos(angle) * distance;
            double z = me.getZ() + Math.sin(angle) * distance;
            double y = me.getY() + r.nextDouble() * 18 - 2;
            BlockPos p = BlockPos.containing(x, y, z);
            if (level.hasChunkAt(p) && level.canSeeSky(p) && level.getBlockState(p).isAir()) {
                level.addAlwaysVisibleParticle(ParticleTypes.SNOWFLAKE, true, x, y, z, vx, -0.08, vz);
            }
        }
    }

    @SubscribeEvent
    public static void renderPrints(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || PRINTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(SnowOnPlayer.WHITE);
        VertexConsumer vc = buffers.getBuffer(type);
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        for (Iterator<Print> it = PRINTS.iterator(); it.hasNext(); ) {
            Print p = it.next();
            float age = (mc.level.getGameTime() - p.born()) / (float) PRINT_LIFE;
            int alpha = (int) (110 * Math.max(0, 1 - age));
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(p.x(), p.y(), p.z()));
            float x = (float) p.x(), y = (float) p.y(), z = (float) p.z(), s = 0.12f;
            vertex(vc, m, x - s, y, z - s, alpha, light);
            vertex(vc, m, x - s, y, z + s, alpha, light);
            vertex(vc, m, x + s, y, z + s, alpha, light);
            vertex(vc, m, x + s, y, z - s, alpha, light);
        }
        pose.popPose();
        buffers.endBatch(type);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, int alpha, int light) {
        vc.vertex(m, x, y, z).color(120, 140, 175, alpha).uv(0, 0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0, 1, 0).endVertex();
    }
}
