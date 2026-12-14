package uz.fasllar.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uz.fasllar.Season;

/** Qishda yomg'ir o'rniga qor yog'adi. */
@Mixin(Biome.class)
public abstract class BiomeMixin {
    @Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
    private void fasllar$winterSnow(BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (Season.current == Season.QISH && ((Biome) (Object) this).hasPrecipitation()) {
            cir.setReturnValue(Biome.Precipitation.SNOW);
        }
    }
}
