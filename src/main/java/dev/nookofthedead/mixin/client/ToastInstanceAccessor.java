package dev.nookofthedead.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.components.toasts.Toast;

/** A notice that is up, and since when it slides in or out (-1 before its first frame), for {@link ToastManagerMixin}. */
@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastManager$ToastInstance")
public interface ToastInstanceAccessor {
    @Accessor("toast")
    Toast nookofthedead$toast();

    @Accessor("animationStartTime")
    long nookofthedead$since();
}
