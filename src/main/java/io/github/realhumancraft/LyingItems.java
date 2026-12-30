package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Dropped items that lie where they fell instead of spinning in the air: they tumble while they fly, bounce once,
 * settle on the ground under both their ends and float on water. Only the picture; the item entity is Minecraft's.
 */
final class LyingItems extends ItemEntityRenderer {
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
    private static final double[] ALONG = {-1, -.5, 0, .5, 1};

    /** A model as it lies: turned by {@code lay}, moved by {@code move}, its underside at 0 and its long side along x. */
    private record Shape(Quaternionf lay, Vector3f move, float length, float height, float width) {}
    private static final Shape NONE = new Shape(null, null, 0, 0, 0);

    private static final class State {
        long pos;
        BlockState at, below;
        double x, z, y; // where it was looked at, and the height of its underside there
        float pitch, roll, yaw;
        final Quaternionf turn = new Quaternionf();
        double flownAge = -1, fall;
        boolean looked;
    }

    private final Map<BakedModel, Shape> shapes = new WeakHashMap<>();
    private final Map<ItemEntity, State> states = new WeakHashMap<>();
    private final RandomSource random = RandomSource.create();
    private final Quaternionf moving = new Quaternionf(), twisted = new Quaternionf();
    private final net.minecraft.client.renderer.entity.ItemRenderer items;

    LyingItems(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }

    @Override
    public void render(ItemEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        ItemStack stack = entity.getItem();
        BakedModel model = null;
        Shape shape = NONE;
        if (!stack.isEmpty() && ClientConfig.ITEMS_LIE.get()) {
            model = items.getModel(stack, entity.level(), null, entity.getId());
            // Minecraft takes its flat trident for the ground in place of the one in the hand.
            if (stack.is(Items.TRIDENT)) model = items.getItemModelShaper().getModelManager().getModel(ModelResourceLocation.inventory(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(Items.TRIDENT)));
            shape = shapes.get(model);
            if (shape == null) shapes.put(model, shape = measure(stack, model));
        }
        // Whatever draws itself (chests, shields, heads) stays Minecraft's.
        if (shape == NONE) {
            super.render(entity, yaw, partial, pose, buffer, light);
            return;
        }
        Level level = entity.level();
        State s = states.get(entity);
        if (s == null) {
            states.put(entity, s = new State());
            s.yaw = RandomSource.create(entity.getId() * 341873128712L).nextFloat() * Mth.TWO_PI;
        }
        double age = entity.getAge() + partial, x = Mth.lerp(partial, entity.xOld, entity.getX()), y = Mth.lerp(partial, entity.yOld, entity.getY()), z = Mth.lerp(partial, entity.zOld, entity.getZ());
        boolean water = entity.isInWater() && !entity.isInLava();
        boolean flying = !water && !entity.isInLava() && !entity.onGround() && !entity.isNoGravity();
        float spin = 0;
        double under; // the underside, from the entity's feet
        Quaternionf turn = s.turn;
        if (water) {
            BlockPos at = entity.blockPosition();
            var fluid = level.getFluidState(at);
            double surface = fluid.is(FluidTags.WATER) && !level.getFluidState(at.above()).is(FluidTags.WATER) ? at.getY() + fluid.getHeight(level, at) : y;
            double wave = age / 12 + entity.bobOffs;
            under = surface - y - shape.height * .4 + Math.sin(wave) * .025;
            turn = moving.rotationY(s.yaw).rotateX((float) Math.sin(wave * .7) * .1f).rotateZ(.12f + (float) Math.cos(wave) * .07f);
            s.looked = false;
            s.flownAge = -1;
        } else if (flying) {
            spin = (float) (age * .45);
            under = 0;
            turn = moving.rotationY(s.yaw).rotateZ(spin);
            s.flownAge = age;
            s.fall = Math.max(0, -entity.getDeltaMovement().y);
            s.looked = false;
        } else {
            BlockPos at = entity.blockPosition();
            BlockState here = level.getBlockState(at), below = level.getBlockState(at.below());
            if (!s.looked || s.pos != at.asLong() || s.at != here || s.below != below || Mth.square(entity.getX() - s.x) + Mth.square(entity.getZ() - s.z) > .004) {
                look(level, entity, shape, s);
                s.pos = at.asLong();
                s.at = here;
                s.below = below;
            }
            under = s.y - y;
            double since = s.flownAge < 0 ? 99 : age - s.flownAge;
            if (since < 8) { // the last of the tumble, and one small hop
                float left = 1 - (float) since / 8;
                spin = Mth.wrapDegrees((float) Math.toDegrees(s.flownAge * .45)) * Mth.DEG_TO_RAD * left * left;
                under += Math.abs(Math.sin(since / 8 * Math.PI)) * Math.min(s.fall, .6) * .35;
                turn = moving.set(s.turn).rotateZ(spin);
            }
        }
        // Turned end over end it needs room under its middle.
        double middle = under + Math.max(shape.height / 2, Math.abs(Mth.cos(spin)) * shape.height / 2 + Math.abs(Mth.sin(spin)) * shape.length / 2);

        int copies = stack.getCount() <= 1 ? 1 : stack.getCount() <= 16 ? 2 : stack.getCount() <= 32 ? 3 : stack.getCount() <= 48 ? 4 : 5;
        random.setSeed(entity.getId() * 31L + 7);
        boolean flat = shape.height < .2f * shape.length;
        for (int i = 0; i < copies; i++) {
            pose.pushPose();
            float dx = 0, up = 0, dz = 0, twist = 0;
            if (i > 0 && flat) { // one on the other, askew
                twist = random.nextFloat() * 1.6f - .8f;
                dx = (random.nextFloat() - .5f) * .16f;
                dz = (random.nextFloat() - .5f) * .16f;
                up = i * shape.height;
            } else if (i > 0) { // side by side like logs, then on top in the hollows
                twist = random.nextFloat() * .3f - .15f;
                dx = (random.nextFloat() - .5f) * shape.length * .2f;
                dz = shape.width * (i < 3 ? 1.05f : .52f) * (i % 2 == 1 ? 1 : -1);
                up = i < 3 ? 0 : shape.height * .9f;
            }
            pose.translate(0, middle, 0);
            pose.mulPose(turn);
            pose.translate(dx, up, dz); // in its own frame, so that a pile on a slope keeps together
            if (twist != 0) pose.mulPose(twisted.rotationY(twist));
            pose.translate(shape.move.x, shape.move.y - shape.height / 2, shape.move.z);
            pose.mulPose(shape.lay);
            items.render(stack, ItemDisplayContext.GROUND, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, model);
            pose.popPose();
        }
        if (shouldShowName(entity)) renderNameTag(entity, entity.getDisplayName(), pose, buffer, light, partial);
    }

    /** The ground under its ends and sides, and from that the height and lean at which it lies. */
    private static void look(Level level, ItemEntity entity, Shape shape, State s) {
        s.x = entity.getX();
        s.z = entity.getZ();
        double feet = entity.getY(), cos = Math.cos(s.yaw), sin = Math.sin(s.yaw);
        var cell = new BlockPos.MutableBlockPos();
        double[][] at = new double[2][ALONG.length], height = new double[2][ALONG.length];
        for (int axis = 0; axis < 2; axis++) {
            double half = (axis == 0 ? shape.length : shape.width) * .45;
            for (int i = 0; i < ALONG.length; i++) {
                at[axis][i] = ALONG[i] * half;
                // Yaw turns x towards -z.
                double dx = axis == 0 ? cos : sin, dz = axis == 0 ? -sin : cos;
                height[axis][i] = ground(level, cell, s.x + at[axis][i] * dx, feet, s.z + at[axis][i] * dz);
            }
        }
        double[] length = Resting.rest(at[0], height[0]), width = Resting.rest(at[1], height[1]);
        s.y = Math.max(length[0], width[0]) + .003;
        s.pitch = (float) Math.atan(length[1]);
        s.roll = (float) Math.atan(width[1]);
        s.turn.rotationY(s.yaw).rotateZ(s.pitch).rotateX(-s.roll);
        s.looked = true;
    }

    /** The highest thing to lie on at this spot, no higher than a step above the feet; a wall beside it counts as none. */
    private static double ground(Level level, BlockPos.MutableBlockPos cell, double x, double feet, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z), top = Mth.floor(feet + .55);
        for (int by = top; by >= top - 2; by--) {
            cell.set(bx, by, bz);
            double h = by + level.getBlockState(cell).getCollisionShape(level, cell).max(Direction.Axis.Y, z - bz, x - bx);
            if (h > feet - 2 && h <= feet + .55) return h;
        }
        return feet - 1;
    }

    /** From the model's own faces as Minecraft places them on the ground; NONE if it has none. */
    private static Shape measure(ItemStack stack, BakedModel model) {
        if (model.isCustomRenderer()) return NONE;
        var pose = new PoseStack();
        var placed = ClientHooks.handleCameraTransforms(pose, model, ItemDisplayContext.GROUND, false);
        pose.translate(-.5f, -.5f, -.5f);
        var points = new ArrayList<Vector3f>();
        var random = RandomSource.create(42);
        for (var pass : placed.getRenderPasses(stack, true)) {
            for (var side : SIDES) {
                for (var quad : pass.getQuads(null, side, random, ModelData.EMPTY, null)) {
                    int[] v = quad.getVertices();
                    for (int i = 0; i < v.length; i += v.length / 4) {
                        points.add(pose.last().pose().transformPosition(Float.intBitsToFloat(v[i]), Float.intBitsToFloat(v[i + 1]), Float.intBitsToFloat(v[i + 2]), new Vector3f()));
                    }
                }
            }
        }
        if (points.isEmpty()) return NONE;
        var box = box(points);
        // Much thinner from front to back than it is tall: it cannot stand, so it lies on its back.
        var lay = new Quaternionf();
        if (box[5] - box[2] < .6f * (box[4] - box[1])) {
            points.forEach(p -> p.rotateX(-Mth.HALF_PI));
            double mx = 0, mz = 0, xx = 0, zz = 0, xz = 0;
            for (var p : points) { mx += p.x; mz += p.z; }
            mx /= points.size();
            mz /= points.size();
            for (var p : points) { xx += (p.x - mx) * (p.x - mx); zz += (p.z - mz) * (p.z - mz); xz += (p.x - mx) * (p.z - mz); }
            float long_ = (float) (.5 * Math.atan2(2 * xz, xx - zz)); // the way it is longest, brought to x
            points.forEach(p -> p.rotateY(long_));
            lay.rotationY(long_).rotateX(-Mth.HALF_PI);
            box = box(points);
        }
        return new Shape(lay, new Vector3f(-(box[0] + box[3]) / 2, -box[1], -(box[2] + box[5]) / 2), box[3] - box[0], box[4] - box[1], box[5] - box[2]);
    }

    private static float[] box(Iterable<Vector3f> points) {
        float[] b = {9, 9, 9, -9, -9, -9};
        for (var p : points) {
            b[0] = Math.min(b[0], p.x); b[1] = Math.min(b[1], p.y); b[2] = Math.min(b[2], p.z);
            b[3] = Math.max(b[3], p.x); b[4] = Math.max(b[4], p.y); b[5] = Math.max(b[5], p.z);
        }
        return b;
    }
}
