package dev.nookofthedead.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookofthedead.client.FilmCamera;
import net.minecraft.client.gui.Hud;

/**
 * "Saving world" at the lower right keeps off a film too ({@link FilmCamera#holdsNotices}; the user, 2026-12-23): the
 * game draws it after the HUD's layers, not as one of them. The world is saved as ever.
 */
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "extractSavingIndicator", at = @At("HEAD"), cancellable = true)
    private void nookofthedead$notOverAFilm(CallbackInfo info) {
        if (FilmCamera.holdsNotices()) {
            info.cancel();
        }
    }
}
