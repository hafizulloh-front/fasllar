package uz.fasllar;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Fasllar.ID)
public class Fasllar {
    public static final String ID = "fasllar";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> SOYABON =
            ITEMS.register("soyabon", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue DAYS, SAMPLES;
    public static final ForgeConfigSpec.BooleanValue TEMPERATURE, DECORATIONS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        DAYS = b.comment("Bitta fasl necha kun").defineInRange("faslKunlari", 35, 1, 1000);
        SAMPLES = b.comment("Kompyuter qotsa kamaytiring").defineInRange("blokYangilanishi", 6, 1, 200);
        TEMPERATURE = b.comment("Sovqotish va issiqlash").define("harorat", true);
        DECORATIONS = b.comment("Qishloqda fasliy bezaklar").define("qishloqBezaklari", true);
        SPEC = b.build();
    }

    public Fasllar() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::tabs);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC);
        Net.register();
    }

    private void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(SOYABON);
    }
}
