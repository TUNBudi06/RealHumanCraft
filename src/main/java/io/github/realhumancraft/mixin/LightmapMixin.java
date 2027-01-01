package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Night;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.neoforged.neoforge.client.extensions.IDimensionSpecialEffectsExtension;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;

/** Dark nights: each sky's light map goes through Night, for skies that do not change it themselves. */
@Mixin(DimensionSpecialEffects.class)
abstract class LightmapMixin implements IDimensionSpecialEffectsExtension {
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker, float skyLight, int pixelX, int pixelY, Vector3f colors) {
        Night.adjust(level, skyDarken, pixelX, pixelY, colors);
    }
}
