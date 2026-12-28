package io.github.realhumancraft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.realhumancraft.BodyScreen;
import io.github.realhumancraft.Dressing;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A piece that is still being put on isn't drawn. */
@Mixin({HumanoidArmorLayer.class, CustomHeadLayer.class, ElytraLayer.class})
abstract class ArmorLayerMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack rhc$worn(LivingEntity body, EquipmentSlot slot, Operation<ItemStack> original) {
        return Dressing.waits(body, slot) || BodyScreen.bare() ? ItemStack.EMPTY : original.call(body, slot);
    }
}
