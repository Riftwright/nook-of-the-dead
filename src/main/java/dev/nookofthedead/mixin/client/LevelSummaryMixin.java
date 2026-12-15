package dev.nookofthedead.mixin.client;

import java.nio.file.Files;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.storage.LevelSummary;

/** In the world list, a world begun in the zombie world says so after its mode: "サバイバル・ゾンビの世界から開始". */
@Mixin(LevelSummary.class)
abstract class LevelSummaryMixin {
    @Shadow
    public abstract String getLevelId();

    @ModifyVariable(method = "createInfo", at = @At("STORE"), ordinal = 0)
    private MutableComponent nookofthedead$stranded(MutableComponent mode) {
        try {
            if (Files.exists(Minecraft.getInstance().getLevelSource().getBaseDir().resolve(this.getLevelId())
                    .resolve("data/nookofthedead/stranded.dat"))) {
                mode.append(Component.translatable("selectWorld.nookofthedead.stranded"));
            }
        } catch (RuntimeException ignored) {
            // a world folder that cannot be read: shown as it was
        }
        return mode;
    }
}
