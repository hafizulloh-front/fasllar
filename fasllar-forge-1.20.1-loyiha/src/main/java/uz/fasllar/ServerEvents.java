package uz.fasllar;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = Fasllar.ID)
public class ServerEvents {
    private static final int RADIUS = 64;
    private static Season last;
    private static long lastWeatherDay = -1;
    private static float targetAngle = 0, angle = 0, targetPower = 0.3f;

    @SubscribeEvent
    public static void worldTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return; // boshqa olamlarga tegmaydi

        Season.current = Season.of(level.getDayTime(), Fasllar.DAYS.get());
        if (Season.current != last) {
            last = Season.current;
            lastWeatherDay = -1;
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(Component.literal("Fasl: " + Season.current.title), true);
            }
        }
        weather(level);
        wind(level);
        long time = level.getGameTime();
        if (time % 40 == 0) Net.sendAll();
        if (time % 4 == 0) {
            for (ServerPlayer player : level.players()) updateAround(level, player);
        }
        if (time % 200 == 0 && Fasllar.DECORATIONS.get()) Villages.update(level);
    }

    private static void weather(ServerLevel level) {
        long day = level.getDayTime() / 24000L;
        if (day == lastWeatherDay) return;
        lastWeatherDay = day;
        float chance = switch (Season.current) {
            case QISH -> 0.5f;
            case BAHOR -> 0.55f;
            case YOZ -> 0.1f;
            case KUZ -> 0.45f;
        };
        RandomSource r = level.random;
        boolean wet = r.nextFloat() < chance;
        int duration = 6000 + r.nextInt(12000);
        boolean storm = wet && Season.current != Season.QISH && r.nextFloat() < 0.15f;
        level.setWeatherParameters(wet ? 0 : duration, wet ? duration : 0, wet, storm);
    }

    private static void wind(ServerLevel level) {
        RandomSource r = level.random;
        if (level.getGameTime() % 1200 == 0) {
            targetAngle = angle + (r.nextFloat() - 0.5f) * 2f;
            targetPower = r.nextFloat() * (Season.current == Season.QISH ? 1f : 0.6f);
            if (level.isRaining()) targetPower = Math.min(1f, targetPower + 0.3f);
        }
        angle += (targetAngle - angle) * 0.005f;
        Season.windPower += (targetPower - Season.windPower) * 0.005f;
        Season.windX = (float) Math.cos(angle);
        Season.windZ = (float) Math.sin(angle);
    }

    private static void updateAround(ServerLevel level, ServerPlayer player) {
        RandomSource r = level.random;
        for (int i = 0; i < Fasllar.SAMPLES.get(); i++) {
            int x = player.getBlockX() + r.nextInt(RADIUS * 2 + 1) - RADIUS;
            int z = player.getBlockZ() + r.nextInt(RADIUS * 2 + 1) - RADIUS;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
            if (Season.current == Season.QISH) {
                freeze(level, top);
            } else {
                thaw(level, top);
            }
            plants(level, top);
        }
    }

    private static void freeze(ServerLevel level, BlockPos top) {
        if (!level.getBiome(top).value().hasPrecipitation()) return;
        BlockPos below = top.below();
        BlockState ground = level.getBlockState(below);
        if (ground.is(Blocks.WATER) && level.getFluidState(below).getType() == Fluids.WATER) {
            level.setBlockAndUpdate(below, Blocks.ICE.defaultBlockState());
            return;
        }
        if (!level.isRaining()) return;

        // Shamol qorni to'siqqa olib borib uradi: devor oldida uyum balandroq bo'ladi
        Direction downwind = Direction.getNearest(Season.windX, 0, Season.windZ);
        BlockPos wall = top.relative(downwind);
        boolean drift = level.hasChunkAt(wall) && level.getBlockState(wall).isSolidRender(level, wall);
        int max = drift ? 2 + Math.round(Season.windPower * 4) : 2;

        BlockState here = level.getBlockState(top);
        if (here.is(Blocks.SNOW)) {
            int layers = here.getValue(SnowLayerBlock.LAYERS);
            if (layers < max && level.random.nextFloat() < (drift ? 0.6f : 0.2f)) {
                level.setBlockAndUpdate(top, here.setValue(SnowLayerBlock.LAYERS, layers + 1));
            }
        } else if (here.isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, top)) {
            level.setBlockAndUpdate(top, Blocks.SNOW.defaultBlockState());
        }
    }

    private static void thaw(ServerLevel level, BlockPos top) {
        if (level.getBiome(top).value().getBaseTemperature() < 0.15f) return; // doimiy qorli joylar
        for (BlockPos pos : new BlockPos[] {top, top.below()}) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.SNOW)) {
                int layers = state.getValue(SnowLayerBlock.LAYERS);
                if (layers > 1) {
                    level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1));
                } else {
                    level.removeBlock(pos, false);
                }
                return;
            }
            if (state.is(Blocks.ICE)) {
                level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                return;
            }
        }
    }

    private static boolean isVanilla(Block block) {
        return "minecraft".equals(ForgeRegistries.BLOCKS.getKey(block).getNamespace());
    }

    /** Ekinlar: bahorda tez o'sadi, qishda ochiq havoda asta quriydi. */
    private static void plants(ServerLevel level, BlockPos top) {
        for (BlockPos pos : new BlockPos[] {top, top.below()}) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropBlock) || !isVanilla(state.getBlock())) continue;
            if (Season.current == Season.BAHOR) {
                state.randomTick(level, pos, level.random);
            } else if (Season.current == Season.QISH && !Shelter.hasRoof(level, pos)
                    && level.getBrightness(LightLayer.BLOCK, pos) < 10 && level.random.nextFloat() < 0.05f) {
                level.destroyBlock(pos, false);
            }
        }
    }

    @SubscribeEvent
    public static void cropGrow(BlockEvent.CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (Season.current != Season.QISH || !isVanilla(e.getState().getBlock())) return;
        boolean greenhouse = Shelter.hasRoof(level, e.getPos())
                && level.getBrightness(LightLayer.BLOCK, e.getPos()) >= 10;
        if (!greenhouse) e.setResult(Event.Result.DENY);
    }

    /** Qishda tabiiy moblar kamayadi. Fermadagi hayvonlarga tegilmaydi. */
    @SubscribeEvent
    public static void spawn(MobSpawnEvent.FinalizeSpawn e) {
        if (Season.current != Season.QISH || e.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!(e.getLevel().getLevel().dimension() == Level.OVERWORLD)) return;
        if (!"minecraft".equals(ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType()).getNamespace())) return;
        BlockPos pos = e.getEntity().blockPosition();
        boolean surface = e.getLevel().canSeeSky(pos);
        boolean monster = e.getEntity().getType().getCategory() == MobCategory.MONSTER;
        float keep = !surface ? 1f : monster ? 0.2f : 0.3f;
        if (e.getLevel().getRandom().nextFloat() > keep) e.setSpawnCancelled(true);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (!Fasllar.TEMPERATURE.get() || p.isCreative() || p.isSpectator()) return;
        Level level = p.level();
        if (level.dimension() != Level.OVERWORLD) return;
        BlockPos pos = p.blockPosition().above();
        boolean umbrella = p.getMainHandItem().is(Fasllar.SOYABON.get())
                || p.getOffhandItem().is(Fasllar.SOYABON.get());

        if (Season.current == Season.QISH) {
            if (!p.canFreeze() || level.getBrightness(LightLayer.BLOCK, pos) >= 11) return;
            if (p.tickCount % 40 == 0) {
                p.getPersistentData().putBoolean("fasllarWarm", Shelter.isWarmRoom(level, pos));
            }
            if (p.getPersistentData().getBoolean("fasllarWarm")) return;
            // O'yin har tikda 2 ta ayiradi. Zirhsiz va shamolda tezroq sovqotasiz.
            boolean armored = !p.getInventory().getArmor().stream().allMatch(ItemStack::isEmpty);
            boolean slow = umbrella || armored;
            int add = slow && p.tickCount % 2 == 0 ? 2 : 3;
            p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 2, p.getTicksFrozen() + add));
        } else if (Season.current == Season.YOZ && p.tickCount % 100 == 0) {
            if (umbrella || !level.isDay() || level.isRaining() || !level.canSeeSky(pos) || p.isInWater()) return;
            p.getFoodData().causeFoodExhaustion(0.8f);
            if (level.getDayTime() % 24000 > 4000 && level.getDayTime() % 24000 < 9000) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 110, 0, true, false));
            }
        }
    }

    @SubscribeEvent
    public static void discount(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(e.getTarget() instanceof Villager villager)) return;
        for (MerchantOffer offer : villager.getOffers()) {
            int count = offer.getBaseCostA().getCount();
            if (count > 1 && offer.getSpecialPriceDiff() == 0) {
                offer.addToSpecialPriceDiff(-Math.max(1, count / 4));
            }
        }
    }

    @SubscribeEvent
    public static void trades(VillagerTradesEvent e) {
        if (e.getType() == VillagerProfession.FARMER) {
            e.getTrades().get(2).add((trader, random) -> new MerchantOffer(
                    new ItemStack(Items.EMERALD, 2), new ItemStack(Items.GOLDEN_CARROT, 4), 12, 5, 0.05f));
        } else if (e.getType() == VillagerProfession.LEATHERWORKER) {
            e.getTrades().get(1).add((trader, random) -> new MerchantOffer(
                    new ItemStack(Items.EMERALD, 3), new ItemStack(Items.LEATHER_CHESTPLATE), 8, 3, 0.05f));
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("fasl")
                .executes(ctx -> {
                    long time = ctx.getSource().getServer().overworld().getDayTime();
                    int days = Fasllar.DAYS.get();
                    long left = days - Math.floorMod(time / 24000L, (long) days);
                    String msg = "Fasl: " + Season.of(time, days).title + ", keyingisiga " + left + " kun";
                    ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                    return 1;
                })
                .then(Commands.literal("keyingi").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerLevel level = ctx.getSource().getServer().overworld();
                    long length = 24000L * Fasllar.DAYS.get();
                    level.setDayTime((level.getDayTime() / length + 1) * length + 1000);
                    ctx.getSource().sendSuccess(() -> Component.literal("Keyingi faslga o'tildi"), true);
                    return 1;
                })));
    }
}
