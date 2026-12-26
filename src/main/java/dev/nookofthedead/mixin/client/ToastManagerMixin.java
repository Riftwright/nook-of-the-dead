package dev.nookofthedead.mixin.client;

import java.util.BitSet;
import java.util.Deque;
import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookofthedead.client.FilmCamera;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;

/**
 * The game's notices at the top right ("New Recipes Unlocked!") keep off a film ({@link FilmCamera#holdsNotices}; the
 * user, 2026-12-23): they are no layer of the HUD, so hiding that left them. They wait, their sounds with them, and show
 * once the film is over: those that come meanwhile, and those already up, put back in the queue - left to run out unseen,
 * one took with it the recipes unlocked during the film, which the game adds to the notice that is up.
 */
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
    @Shadow
    @Final
    private List<?> visibleToasts;
    @Shadow
    @Final
    private BitSet occupiedSlots;
    @Shadow
    @Final
    private Deque<Toast> queued;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void nookofthedead$waitForTheFilm(CallbackInfo info) {
        if (!FilmCamera.holdsNotices()) {
            return;
        }
        for (Object up : this.visibleToasts.reversed()) {
            var instance = (ToastInstanceAccessor) up;
            Toast toast = instance.nookofthedead$toast();
            // one on its way out has been read; one not drawn yet (-1) has not settled whether it wants to be seen
            if (instance.nookofthedead$since() == -1L || toast.getWantedVisibility() == Toast.Visibility.SHOW) {
                this.queued.addFirst(toast);
            }
        }
        this.visibleToasts.clear();
        this.occupiedSlots.clear();
        info.cancel();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void nookofthedead$notOverAFilm(CallbackInfo info) {
        if (FilmCamera.holdsNotices()) {
            info.cancel();
        }
    }
}
