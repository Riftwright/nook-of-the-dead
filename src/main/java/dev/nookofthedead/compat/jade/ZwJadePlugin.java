package dev.nookofthedead.compat.jade;

import dev.nookofthedead.NookOfTheDead;
import dev.nookofthedead.client.FilmCamera;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade, when installed: nothing of it over a film - in the opening's last view, back at one's own eyes, its box stood over
 * the picture for the block one was looking at (the user, 2026-12-22: "Jadeは隠して"). Loaded by Jade only: nothing here is
 * touched without it.
 */
@WailaPlugin(NookOfTheDead.MODID)
public final class ZwJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addRayTraceCallback((hit, accessor, original) -> FilmCamera.playing() ? null : accessor);
    }
}
