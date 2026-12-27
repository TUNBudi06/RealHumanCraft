package io.github.realhumancraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.realhumancraft.Limbs;
import io.github.realhumancraft.PartPoser;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Priority below the default, so this runs before mods that replace model drawing, such as Sodium. */
@Mixin(value = ModelPart.class, priority = 500)
abstract class ModelPartMixin implements PartPoser.Named {
    @Unique
    private String rhc$name = "";

    @Unique
    private float rhc$bend;

    @Unique
    private Limbs.Left rhc$left;

    @Override
    public Limbs.Left rhc$left() {
        return rhc$left;
    }

    @Override
    public void rhc$left(Limbs.Left left) {
        rhc$left = left;
    }

    @Override
    public float rhc$bend() {
        return rhc$bend;
    }

    @Override
    public void rhc$bend(float angle) {
        rhc$bend = angle;
    }

    @Override
    public String rhc$name() {
        return rhc$name;
    }

    @Override
    public void rhc$name(String name) {
        rhc$name = name;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void rhc$nameChildren(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, CallbackInfo ci) {
        children.forEach((name, part) -> ((PartPoser.Named) (Object) part).rhc$name(name));
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void rhc$render(PoseStack pose, VertexConsumer out, int light, int overlay, int color, CallbackInfo ci) {
        if (PartPoser.busy() || rhc$bend != 0 || rhc$left != null) {
            PartPoser.render((ModelPart) (Object) this, pose, out, light, overlay, color);
            ci.cancel();
        }
    }

    /** Held items and hats ask the part where it is. */
    @Inject(method = "translateAndRotate", at = @At("TAIL"))
    private void rhc$place(PoseStack pose, CallbackInfo ci) {
        PartPoser.attach((ModelPart) (Object) this, pose);
    }

    /** Sleeves and armour bend with the limb under them. */
    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void rhc$bendAlong(ModelPart from, CallbackInfo ci) {
        rhc$bend = ((PartPoser.Named) (Object) from).rhc$bend();
    }
}
