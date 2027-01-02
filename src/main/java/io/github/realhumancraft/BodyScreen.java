package io.github.realhumancraft;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

/**
 * Your own body or a patient's, to choose where the item in hand goes. The model is the real entity, drawn by the same
 * code as in the world; what the mouse finds is worked out from where its model parts really are in this picture. After
 * the choice comes a short step by hand ({@link Steps}) on the zoomed part. Only the wish and how the step went are
 * sent: {@link Actions} decides.
 */
public final class BodyScreen extends Screen {
    /** Ticks the use key is held before the screen opens; let go sooner and it is a tap. */
    private static final int HOLD = 6;
    /** Outer layers of skin and clothes, which would only double the boxes under them. */
    private static final Set<String> OUTER = Set.of("hat", "hat_rim", "jacket", "ear", "cloak", "left_sleeve", "right_sleeve", "left_pants", "right_pants");
    /** Size of the pieces a face of a part is cut into, in pixels of the model. */
    private static final float PIECE = 1.5f;
    private static final float FRONT = (float) Math.PI;

    /** True while this screen draws a body, and while its armour is left off. */
    static boolean drawing;
    private static boolean bare;

    public static boolean bare() {
        return bare;
    }

    /** What can be chosen: a region, and for tongs which arrow in it. */
    record Choice(String region, int wound, float urgency) {}

    /** A small piece of the surface of the model on the screen: four corners, and the region it shows. */
    private record Cell(String region, float[] x, float[] y, float z) {
        boolean holds(double px, double py) {
            boolean in = false, out = false;
            for (int i = 0; i < 4; i++) {
                double side = (x[(i + 1) % 4] - x[i]) * (py - y[i]) - (y[(i + 1) % 4] - y[i]) * (px - x[i]);
                in |= side > 0;
                out |= side < 0;
            }
            return !(in && out) && (in || out);
        }
    }

    private final LivingEntity subject;
    private final InteractionHand hand;
    private final ItemStack held;
    /** What it is held for, which for a transplant takes the other hand too; null for bare hands. */
    private final Actions.Kind use;
    private final float health;
    private final List<Cell> cells = new ArrayList<>();
    /** The dots of the arrows and wounds in the last picture. */
    private final Map<Vector3f, Integer> dots = new HashMap<>();
    /** From blocks from the feet (x to the body's left, z to its front) to the screen, in the last picture. */
    private final Matrix4f view = new Matrix4f();
    Choice focus;
    /** Pictures drawn; the self-test waits for one before it looks, because ticks can outrun them. */
    int frames;
    private float turn = FRONT, tilt, zoom = 1, panX, panY, moved;
    private boolean hidden;
    private static String lastRegion;
    /** The step being done, or null while the place is still chosen. */
    Steps step;
    private boolean zoomed, started;
    /** The way out of the arrow that is pulled, on the screen. */
    private float[] out;
    /** A choice of bare hands that is no treatment: feeling for a pulse. */
    private static final int PULSE = -3;
    /** What was felt last, how long ago, and where the beat is between 0 and 1. */
    Care.Felt felt;
    private int feltFor;
    private float beat, throb;
    /** The note being written for the focused region, or null. */
    EditBox note;
    private int color;
    private boolean swallow;
    private Button turner, marker, company;
    private final List<AbstractWidget> editor = new ArrayList<>();

    // --- Opening -------------------------------------------------------------

    private record Press(InteractionHand hand, LivingEntity target, ItemStack held, int[] ticks) {}

    private static Press press;

    static void onUse(InputEvent.InteractionKeyMappingTriggered e) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (!e.isUseItem() || player.isSpectator()) return;
        var held = player.getItemInHand(e.getHand());
        var kind = Actions.kindOf(player, e.getHand());
        var hit = mc.hitResult;
        // Bare hands examine: sneaking, at a body, or at nothing for your own.
        boolean bare = kind == null && e.getHand() == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()
                && player.getOffhandItem().isEmpty() && hit != null && (hit instanceof EntityHitResult || hit.getType() == HitResult.Type.MISS);
        // Someone tied or hooded is untied, unhooded or made fast by the same press: that comes first (docs/tombol.md).
        if (bare && hit instanceof EntityHitResult tiedUp && tiedUp.getEntity() instanceof LivingEntity prisoner && (prisoner.hasData(Grapple.BOUND) || Prisoners.hooded(prisoner))) return;
        if (kind == null && !bare) return;
        LivingEntity target = player;
        if (hit instanceof EntityHitResult entity) {
            // Anything else does with it what it always does.
            if (!(entity.getEntity() instanceof LivingEntity body) || !body.isAlive() && !bare && kind != Actions.Kind.SAW || Anatomy.of(body) == null) return;
            target = body;
        }
        // Tongs with nothing to hold on to are just tongs.
        if (kind == Actions.Kind.PULL && Stuck.of(target).stream().noneMatch(s -> Actions.holds(held, s))) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (press != null) return;
        // Doors and chests still open with a treatment in hand, as they did.
        if (target == player && hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK
                && mc.gameMode.useItemOn(player, e.getHand(), block).consumesAction()) return;
        press = new Press(e.getHand(), target, held, new int[1]);
    }

    /** Tells a tap from a held key. */
    static void hold(Minecraft mc) {
        var p = press;
        if (p == null) return;
        if (mc.screen != null || !mc.player.isAlive() || !ItemStack.isSameItem(p.held, mc.player.getItemInHand(p.hand))) press = null;
        else if (!mc.options.keyUse.isDown()) {
            press = null;
            if (!p.held.isEmpty()) send(p.hand, p.target, "", -1);
            else if (p.target != mc.player) touch(mc, p);
        } else if (++p.ticks[0] >= HOLD) {
            press = null;
            mc.setScreen(new BodyScreen(p.target, p.hand, p.held));
        }
    }

    /** A short press with bare hands does what it did before there was a screen. */
    private static void touch(Minecraft mc, Press p) {
        var at = new EntityHitResult(p.target);
        if (!mc.gameMode.interactAt(mc.player, p.target, at, p.hand).consumesAction()) mc.gameMode.interact(mc.player, p.target, p.hand);
    }

    private static void send(InteractionHand hand, LivingEntity target, String region, int wound) {
        send(hand, target, region, wound, false);
    }

    private static void send(InteractionHand hand, LivingEntity target, String region, int wound, boolean steps) {
        PacketDistributor.sendToServer(new Actions.Ask(hand == InteractionHand.OFF_HAND, target.getId(), region, wound, steps));
    }

    BodyScreen(LivingEntity subject, InteractionHand hand, ItemStack held) {
        super(subject == Minecraft.getInstance().player ? Component.translatable("realhumancraft.screen.own") : subject.getDisplayName());
        this.subject = subject;
        this.hand = hand;
        this.held = held;
        use = held.isEmpty() ? null : Actions.kindOf(Minecraft.getInstance().player, hand);
        health = Health.condition(Minecraft.getInstance().player);
    }

    // --- What the screen knows -------------------------------------------------

    /** What an examination found out about others, until the world closes. */
    static final Map<UUID, Map<String, Float>> EXAMINED = new HashMap<>();

    static void examined(LivingEntity body) {
        EXAMINED.put(body.getUUID(), Injuries.copy(Injuries.of(body)));
    }

    static void clear() {
        EXAMINED.clear();
        press = null;
        lastRegion = null;
    }

    /** Everything the item can go to, the most urgent first. */
    List<Choice> choices() {
        List<Choice> all = new ArrayList<>();
        var kind = use;
        if (held.isEmpty()) {
            // Joints that are out come first, then where a pulse can be felt.
            for (String region : Anatomy.of(subject).regions()) {
                if (Actions.fits(Actions.Kind.RESET, subject, region)) all.add(new Choice(region, -1, Actions.urgency(Actions.Kind.RESET, subject, region)));
            }
            for (String region : Anatomy.of(subject).regions()) {
                if (Prosthetics.on(subject, region)) all.add(new Choice(region, -1, 0));
            }
            for (String region : Anatomy.of(subject).regions()) {
                if (Care.pulsePoint(region) && Vitals.get(subject, region + ".lost") == 0 && all.stream().noneMatch(c -> c.region.equals(region))) all.add(new Choice(region, PULSE, 0));
            }
        } else if (kind == Actions.Kind.PULL) {
            var stuck = Stuck.of(subject);
            for (int i = 0; i < stuck.size(); i++) {
                var s = stuck.get(i);
                if (!held.is(Things.TWEEZERS) || Actions.holds(held, s)) all.add(new Choice(s.region(), i, s.depth() + Vitals.get(subject, s.region() + ".bleed")));
            }
        } else for (String region : Anatomy.of(subject).regions()) {
            if (offered(kind, region) && !behind(region)) all.add(new Choice(region, -1, Actions.urgency(kind, subject, region)));
        }
        all.sort(Comparator.comparingDouble(c -> -c.urgency));
        return all;
    }

    /** What the screen lets one choose: an organ is only known to be hurt after an examination. */
    private boolean offered(Actions.Kind kind, String region) {
        if (kind != Actions.Kind.SURGERY) return Actions.fits(kind, subject, region);
        return Actions.flesh(subject) && Vitals.get(subject, region + ".lost") == 0
                && (Actions.organHurt(found(), Anatomy.of(subject), region) > 0 || Vitals.get(subject, region + ".crooked") > 0);
    }

    private Map<String, Float> found() {
        return subject == minecraft.player ? minecraft.player.getExistingData(Exam.LAST).map(Exam::state).orElse(Map.of()) : EXAMINED.getOrDefault(subject.getUUID(), Map.of());
    }

    /** Nobody bandages their own back: neither while looking at it nor when that is where the wounds are. */
    boolean behind(String region) {
        var kind = use;
        return subject == minecraft.player && (kind == Actions.Kind.BANDAGE || kind == Actions.Kind.KIT || kind == Actions.Kind.SURGERY) && (region.equals("chest") || region.equals("belly"))
                && (Math.cos(turn) > 0.3 || Actions.onBack(subject, region));
    }

    private Choice first(String region) {
        return choices().stream().filter(c -> c.region.equals(region)).findFirst().orElse(new Choice(region, -2, 0));
    }

    /** The region under this place of the screen, or null. */
    String pick(double x, double y) {
        Cell front = null;
        for (var c : cells) if ((front == null || c.z > front.z) && c.holds(x, y)) front = c;
        return front == null ? null : front.region;
    }

    /** What can be felt and seen there; what only an examination shows comes from the last one. */
    private List<Component> seen(String region) {
        List<String> words = new ArrayList<>();
        java.util.function.Function<String, Float> of = channel -> Vitals.get(subject, region + "." + channel);
        if (of.apply("lost") > 0) words.add("lost");
        if (of.apply("bleed") >= 0.35f) words.add("bleed_hard");
        else if (of.apply("bleed") > 0.05f) words.add("bleed");
        if (of.apply("muscle") >= 0.5f || of.apply("cut") >= 0.6f) words.add("torn");
        else if (of.apply("cut") > 0.05f) words.add("cut");
        if (of.apply("prosthetic") > 0) words.add("prosthetic");
        for (String wound : List.of("dislocated", "loose", "hole", "burn", "bite", "crooked", "stuck", "bandage", "tourniquet", "splint", "cast", "salve", "tight", "slack", "seam")) if (of.apply(wound) > 0.05f) words.add(wound);
        if (of.apply("bruise") >= 0.3f || of.apply("bone") >= 0.5f) words.add("swollen");
        if (of.apply("lost") == 0 && (of.apply("bone") >= 0.5f || Vitals.pain(subject, region) >= 0.4f)) words.add("hurts");
        var found = found();
        if (of.apply("numb") > 0.05f) words.add("numb");
        if (Actions.organHurt(found, Anatomy.of(subject), region) > 0) words.add("organ");
        if (found.getOrDefault(region + ".bone", 0f) >= 0.5f) words.add("broken");
        if (found.getOrDefault(region + ".infection", 0f) > 0.05f) words.add("infected");
        if (words.isEmpty()) words.add("fine");
        return words.stream().<Component>map(w -> Component.translatable("realhumancraft.screen." + w)).toList();
    }

    // --- The screen ----------------------------------------------------------

    private int column() {
        return Math.clamp(width / 3, 92, 150);
    }

    @Override
    protected void init() {
        int x = width - column() + 4, w = column() - 8;
        addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.back", ScreenKeys.name(ScreenKeys.TURN_ROUND)), b -> turnRound()).bounds(x, height - 58, w, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.reset", ScreenKeys.name(ScreenKeys.RESET)), b -> reset()).bounds(x, height - 40, w, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.bare", ScreenKeys.name(ScreenKeys.HIDE)), b -> hidden = !hidden).bounds(x, height - 22, w, 16).build());
        marker = addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.mark", ScreenKeys.name(ScreenKeys.MARK)), b -> write()).bounds(x, height - 76, w / 2 - 1, 16).build());
        turner = addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.turn", ScreenKeys.name(ScreenKeys.TURN_OVER)), b -> turnOver()).bounds(x + w / 2 + 1, height - 76, w - w / 2 - 1, 16).build());
        note = null;
        editor.clear();
        marker.active = turner.visible = false;
        company = addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.company"), b -> {
            PacketDistributor.sendToServer(new Company.Keep(subject.getId()));
            onClose();
        }).bounds(x, height - 94, w, 16).build());
        company.visible = false;
        // A window resized during a step: zoom in and lay the step out again.
        if (step == null) return;
        renderables.forEach(r -> ((AbstractWidget) r).visible = false);
        zoom = 1;
        panX = panY = 0;
        zoomed = step.placed = false;
    }

    private void turnRound() {
        turn = Math.abs(turn - FRONT) < 0.1f ? 0 : FRONT;
        tilt = 0;
    }

    /** A limp body really is rolled over, on every screen; so what was the back now lies on top. */
    private void turnOver() {
        if (turner.visible) PacketDistributor.sendToServer(new Care.Turn(subject.getId()));
        turnRound();
    }

    private Care.Flag flag(String region) {
        return Care.flags(subject).stream().filter(f -> f.region().equals(region)).findFirst().orElse(null);
    }

    /** Opens the line to write a mark's note in, over the lower buttons. */
    void write() {
        if (note != null || step != null || focus == null) return;
        var old = flag(focus.region);
        color = old == null ? 0 : old.color();
        String region = focus.region;
        int x = width - column() + 4, w = column() - 8;
        renderables.forEach(r -> ((AbstractWidget) r).visible = false);
        note = new EditBox(font, x, height - 58, w, 16, Component.translatable("realhumancraft.screen.note"));
        note.setMaxLength(Care.LETTERS);
        note.setValue(old == null ? "" : old.text());
        note.setHint(Component.translatable("realhumancraft.screen.note"));
        editor.add(addRenderableWidget(note));
        editor.add(addRenderableWidget(Button.builder(colorName(), b -> colour(b, 1)).bounds(x, height - 40, w, 16).build()));
        editor.add(addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.save"), b -> pin(region, color)).bounds(x, height - 22, w / 2 - 1, 16).build()));
        editor.add(addRenderableWidget(Button.builder(Component.translatable("realhumancraft.screen.unmark"), b -> pin(region, -1)).bounds(x + w / 2 + 1, height - 22, w - w / 2 - 1, 16).build()));
        setFocused(note);
    }

    private Component colorName() {
        return Component.translatable("realhumancraft.colour." + Care.NAMES[color]).withColor(Care.COLORS[color] == 0xFF202020 ? 0xFF808080 : Care.COLORS[color]);
    }

    private void colour(Button button, int by) {
        color = Math.floorMod(color + by, Care.COLORS.length);
        button.setMessage(colorName());
        setFocused(note);
    }

    private void pin(String region, int chosen) {
        PacketDistributor.sendToServer(new Care.Pin(subject.getId(), region, chosen, note.getValue()));
        closeNote();
    }

    private void closeNote() {
        editor.forEach(this::removeWidget);
        editor.clear();
        note = null;
        setFocused(null);
        renderables.forEach(r -> ((AbstractWidget) r).visible = true);
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        // The letter of the key that opened the note is not part of it.
        if (swallow) {
            swallow = false;
            return true;
        }
        return super.charTyped(typed, modifiers);
    }

    /** A pulse the server let this hand feel. */
    static void felt(Care.Felt felt) {
        if (!(Minecraft.getInstance().screen instanceof BodyScreen s) || s.subject.getId() != felt.target()) return;
        s.felt = felt;
        s.feltFor = 0;
        s.beat = 0.9f;
    }

    /** The patient moved under the hand. */
    static void struggled(int target, boolean over) {
        if (!(Minecraft.getInstance().screen instanceof BodyScreen s) || s.subject.getId() != target || s.step == null) return;
        s.step.jolt();
        if (!over) return;
        s.step.sent = true;
        s.onClose();
    }

    /** The beat under the fingers, at the heart's own pace, for a few seconds. */
    private void feel() {
        throb = Math.max(0, throb - 0.2f);
        if (felt == null || ++feltFor > 20 * 8) {
            felt = null;
            return;
        }
        if (felt.rate() == 0) return;
        // An irregular heart skips and hurries.
        beat += felt.rate() / 1200 * (felt.irregular() ? 0.3f + 1.4f * minecraft.player.getRandom().nextFloat() : 1);
        if (beat < 1) return;
        beat = 0;
        throb = 1;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 1.1f, (felt.weak() ? 0.15f : 0.5f) * ClientConfig.BODY_SOUNDS.get() / 100));
    }

    private void reset() {
        turn = FRONT;
        tilt = panX = panY = 0;
        zoom = 1;
        hidden = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        var player = minecraft.player;
        // Danger, a patient out of reach and an empty hand all end it.
        if (!player.isAlive() || Vitals.down(player) || Health.condition(player) <= health - 0.2f || subject.isRemoved() || !subject.isAlive() && !held.isEmpty() && use != Actions.Kind.SAW
                || subject != player && subject.distanceTo(player) > 3.5 || !ItemStack.isSameItem(held, player.getItemInHand(hand))) {
            onClose();
            return;
        }
        feel();
        marker.active = focus != null;
        if (note == null && step == null) turner.visible = subject != player && Ragdolls.of(subject) != null;
        if (note == null && step == null) company.visible = held.isEmpty() && subject != player && Company.needs(subject);
        if (step == null) return;
        step.tick();
        boolean works = Works.busy(player);
        started |= works;
        if (step.done && !step.sent && step.age >= Steps.SHOWS && step.next() instanceof Steps next) {
            step = next;
        } else if (step.done && !step.sent && step.age >= Steps.SHOWS) {
            step.sent = true;
            PacketDistributor.sendToServer(new Actions.Step(subject.getId(), focus.region, step.quality, step.tight, false));
            onClose();
        } else if (!works && (started || step.age > 40)) onClose();
    }

    /** Whatever closes the screen breaks an unfinished step off. */
    @Override
    public void removed() {
        if (step == null) return;
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        if (!step.sent && minecraft.getConnection() != null) PacketDistributor.sendToServer(new Actions.Step(subject.getId(), focus.region, 0, 0, true));
        step.sent = true;
    }

    /** How far the hand shakes, in pixels: hurt, faint and worn out people are unsteady, and more on themselves. */
    private float shake() {
        var player = minecraft.player;
        float shake = 5 * Vitals.get(player, "vital.pain") + 12 * Vitals.get(player, "vital.blood")
                + 4 * Math.max(Vitals.get(player, "vital.sleep"), Vitals.get(player, "vital.spent")) + 6 * Math.min(1, Math.abs(Motion.stagger(player)));
        // With one hand left, until it has learnt the work of the other.
        if (Vitals.armLost(player, net.minecraft.world.entity.HumanoidArm.LEFT) || Vitals.armLost(player, net.minecraft.world.entity.HumanoidArm.RIGHT)) {
            shake += 5 * (1 - Vitals.get(player, Gait.SKILL));
        }
        // A hook or an iron hand is no good at fine work.
        if (Prosthetics.grade(Injuries.of(player), Gait.usual(player) == net.minecraft.world.entity.HumanoidArm.LEFT ? "left" : "right", false) > 0) shake += 10 * (1 - Gait.of(player).sure());
        // Cold hands shake: frozen in powder snow, or out in the cold at night far from a fire.
        var at = player.blockPosition();
        boolean chilly = player.level().getBiome(at).value().coldEnoughToSnow(at) && player.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at) < 8 && !player.level().isDay();
        shake += 6 * Math.max(player.getPercentFrozen(), chilly ? 0.5f : 0);
        // Practice steadies the hand (tahap 6): a practised one shakes less than half as much.
        shake *= 1 - 0.55f * Vitals.get(player, Actions.MEDIC);
        return Math.min(14, shake * (subject == player ? 1.3f : 1));
    }

    /** No blur: what goes on around stays in sight. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // Darker during a step, so that nothing behind it is mistaken for a part of it.
        g.fill(0, 0, width, height, step == null ? 0x90000000 : 0xD0000000);
        g.fill(width - column(), 0, width, height, 0xA0000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        frames++;
        renderBackground(g, mouseX, mouseY, partial);
        // Zoomed in, the body must not run into the words.
        if (step != null) g.enableScissor(0, 0, width - column(), height);
        body(g);
        var choices = step == null ? choices() : List.<Choice>of();
        overlay(g, choices);
        if (step != null) {
            g.disableScissor();
            stepped(g);
            return;
        }
        text(g);
        for (var child : renderables) child.render(g, mouseX, mouseY, partial);
    }

    /** First zooms in on the chosen part; once a picture of it has been drawn, the step goes on top. */
    private void stepped(GuiGraphics g) {
        float left = Float.MAX_VALUE, top = left, right = -left, bottom = -left;
        for (var c : cells) {
            if (!c.region.equals(focus.region)) continue;
            for (int i = 0; i < 4; i++) {
                left = Math.min(left, c.x[i]);
                right = Math.max(right, c.x[i]);
                top = Math.min(top, c.y[i]);
                bottom = Math.max(bottom, c.y[i]);
            }
        }
        float space = width - column();
        // A stump has nothing left to zoom on.
        if (right < left) {
            left = space / 2 - 30;
            right = space / 2 + 30;
            top = height / 2f - 50;
            bottom = height / 2f + 50;
            zoomed = true;
        }
        float x = (left + right) / 2, y = (top + bottom) / 2;
        if (!zoomed) {
            zoomed = true;
            float closer = Math.clamp(height * 0.26f / (bottom - top) * zoom, 1, 2.2f) / zoom;
            panX = -(x - space / 2 - panX) * closer;
            panY = -(y - height / 2f - panY) * closer;
            zoom *= closer;
        } else {
            if (!step.placed) step.place(x, y, right - left, bottom - top, out);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            step.draw(g, font);
        }
        var rows = font.split(step.line(), (int) space - 8);
        int at = height - 6 - rows.size() * 10;
        g.fill(0, at - 3, (int) space, height, 0xE0000000);
        for (var row : rows) {
            g.drawCenteredString(font, row, (int) space / 2, at, 0xFFFFF2B0);
            at += 10;
        }
        text(g);
    }

    /** The way out of the arrow as this picture shows it, or null when it points at the eye. */
    private float[] way() {
        var stuck = Stuck.of(subject);
        if (use != Actions.Kind.PULL || focus.wound < 0 || focus.wound >= stuck.size()) return null;
        var out = view.transformDirection(stuck.get(focus.wound).way().scale(-1).toVector3f()).normalize();
        float flat = (float) Math.hypot(out.x, out.y);
        return flat < 0.4f ? null : new float[] {out.x / flat, out.y / flat};
    }

    /** Draws the creature standing still and notes where its parts are. */
    private void body(GuiGraphics g) {
        float tall = subject.getDimensions(Pose.STANDING).height(), wide = subject.getDimensions(Pose.STANDING).width();
        float space = width - column(), scale = zoom * Math.min((height - 30) / (tall * 1.35f), space / (wide * 2.4f));
        var pose = g.pose();
        pose.pushPose();
        pose.translate(space / 2 + panX, height / 2f + panY, 200);
        pose.mulPose(new Matrix4f().scaling(scale, scale, -scale));
        pose.mulPose(Axis.ZP.rotation(FRONT));
        pose.mulPose(Axis.XP.rotation(tilt));
        pose.mulPose(Axis.YP.rotation(turn));
        pose.translate(0, -tall / 2, 0);
        view.set(pose.last().pose());
        float body = subject.yBodyRot, bodyBefore = subject.yBodyRotO, head = subject.yHeadRot, headBefore = subject.yHeadRotO, pitch = subject.getXRot(), pitchBefore = subject.xRotO;
        var stance = subject.getPose();
        // The red flash of a blow would hide the wounds.
        int flash = subject.hurtTime;
        subject.hurtTime = 0;
        subject.yBodyRot = subject.yBodyRotO = subject.yHeadRot = subject.yHeadRotO = subject.xRotO = 0;
        subject.setXRot(0);
        if (stance != Pose.STANDING) subject.setPose(Pose.STANDING);
        var dispatcher = minecraft.getEntityRenderDispatcher();
        drawing = true;
        bare = hidden;
        try {
            Lighting.setupForEntityInInventory();
            dispatcher.setRenderShadow(false);
            RenderSystem.runAsFancy(() -> dispatcher.render(subject, 0, 0, 0, 0, 1, pose, g.bufferSource(), 0xF000F0));
            g.flush();
            measure(Ragdoll.findParts(subject, 1, pose).parts);
        } finally {
            drawing = bare = false;
            dispatcher.setRenderShadow(true);
            Lighting.setupFor3DItems();
            subject.hurtTime = flash;
            subject.yBodyRot = body;
            subject.yBodyRotO = bodyBefore;
            subject.yHeadRot = head;
            subject.yHeadRotO = headBefore;
            subject.setXRot(pitch);
            subject.xRotO = pitchBefore;
            if (stance != Pose.STANDING) subject.setPose(stance);
            pose.popPose();
        }
    }

    /** Cuts the faces of the model into small pieces and gives each the region it is in. */
    private void measure(List<PartPoser.Found> parts) {
        cells.clear();
        dots.clear();
        var anatomy = Anatomy.of(subject);
        var size = subject.getDimensions(Pose.STANDING);
        var back = view.invert(new Matrix4f());
        var marks = Marks.of(subject);
        for (var f : parts) {
            String name = ((PartPoser.Named) (Object) f.part()).rhc$name();
            if (OUTER.contains(name) || f.part().cubes.isEmpty()) continue;
            // Arms hang right beside the chest, so only the regions of this part count, if it has any.
            var own = anatomy.regions().stream().filter(r -> Embedded.belongs(r, name)).toList();
            var regions = own.isEmpty() ? anatomy.regions() : own;
            for (var cube : f.part().cubes) {
                for (var face : cube.polygons) {
                    Vector3f a = face.vertices[0].pos, b = face.vertices[1].pos, c = face.vertices[2].pos, d = face.vertices[3].pos;
                    int across = Math.clamp((int) Math.ceil(a.distance(b) / PIECE), 1, 12), down = Math.clamp((int) Math.ceil(a.distance(d) / PIECE), 1, 12);
                    for (int i = 0; i < across * down; i++) {
                        float u = (float) (i % across) / across, v = (float) (i / across) / down, du = 1f / across, dv = 1f / down;
                        float[][] corner = {{u, v}, {u + du, v}, {u + du, v + dv}, {u, v + dv}};
                        var there = new Matrix4f(f.pose());
                        PartPoser.bend(f.part(), a.lerp(b, u + du / 2, new Vector3f()).lerp(d.lerp(c, u + du / 2, new Vector3f()), v + dv / 2).y, there);
                        float[] x = new float[4], y = new float[4];
                        var middle = new Vector3f();
                        for (int k = 0; k < 4; k++) {
                            var p = a.lerp(b, corner[k][0], new Vector3f()).lerp(d.lerp(c, corner[k][0], new Vector3f()), corner[k][1]);
                            there.transformPosition(p.div(16));
                            x[k] = p.x;
                            y[k] = p.y;
                            middle.add(p.mul(0.25f));
                        }
                        float z = middle.z;
                        String region = region(anatomy, regions, back.transformPosition(middle), size.width(), size.height());
                        if (Vitals.get(subject, region + ".lost") == 0) cells.add(new Cell(region, x, y, z));
                    }
                }
            }
            var box = f.part().cubes.getFirst();
            for (var m : marks) {
                if (m.peak() <= 0 || !Marks.PARTS.get(m.part()).equals(name) || focus == null || !m.region().equals(focus.region)) continue;
                var there = new Matrix4f(f.pose());
                float y = box.minY + (float) (1 - m.spot().y) * (box.maxY - box.minY);
                PartPoser.bend(f.part(), y, there);
                dots.put(there.transformPosition(new Vector3f(box.minX + (float) m.spot().x * (box.maxX - box.minX), y, box.minZ + (float) (1 - m.spot().z) * (box.maxZ - box.minZ)).div(16)), -1);
            }
        }
        var stuck = Stuck.of(subject);
        boolean tongs = use == Actions.Kind.PULL;
        if (use == Actions.Kind.TRANSPLANT) ghosts(anatomy, size.width(), size.height());
        for (int i = 0; i < stuck.size(); i++) {
            if (tongs || focus != null && stuck.get(i).region().equals(focus.region)) dots.put(view.transformPosition(stuck.get(i).point().toVector3f()), i);
        }
    }

    /** What is gone has no model to point at, so where it was can be chosen instead. */
    private void ghosts(Anatomy anatomy, float wide, float tall) {
        for (int i = 0; i < anatomy.regions().size(); i++) {
            String region = anatomy.regions().get(i);
            if (!Actions.fits(use, subject, region)) continue;
            float[][] corner = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
            float[] x = new float[4], y = new float[4];
            float z = 0;
            for (int k = 0; k < 4; k++) {
                var at = view.transformPosition(anatomy.point(i, new Vec3(corner[k][0], corner[k][1], 0.5), wide, tall).toVector3f());
                x[k] = at.x;
                y[k] = at.y;
                z += at.z / 4;
            }
            cells.add(new Cell(region, x, y, z));
        }
    }

    /** The region whose box in the anatomy is nearest to a point, which is in blocks from the feet. */
    private static String region(Anatomy anatomy, List<String> among, Vector3f at, float wide, float tall) {
        String nearest = among.getFirst();
        double best = Double.MAX_VALUE;
        for (String name : among) {
            float[] b = anatomy.box(anatomy.regions().indexOf(name));
            double x = Math.max(0, Math.max(b[0] * wide - at.x, at.x - b[3] * wide)), y = Math.max(0, Math.max(b[1] * tall - at.y, at.y - b[4] * tall)),
                    z = Math.max(0, Math.max(b[2] * wide - at.z, at.z - b[5] * wide)), far = x * x + y * y + z * z;
            if (far >= best) continue;
            best = far;
            nearest = name;
        }
        return nearest;
    }

    /** Darkens what the item can't go to, lights what is pointed at and most urgent, and numbers the choices. */
    private void overlay(GuiGraphics g, List<Choice> choices) {
        var usable = step != null ? Set.of(focus.region) : choices.stream().map(Choice::region).collect(java.util.stream.Collectors.toSet());
        String worst = choices.isEmpty() || choices.getFirst().urgency <= 0 ? "" : choices.getFirst().region;
        g.flush();
        // Over armour too. Nearest first, so that each place is coloured once.
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        cells.sort(Comparator.comparingDouble(c -> -c.z));
        var out = g.bufferSource().getBuffer(RenderType.gui());
        for (var c : cells) {
            boolean pointed = step == null && focus != null && c.region.equals(focus.region), can = usable.contains(c.region);
            // The place of a missing limb shows as a faint shape.
            int color = !can ? pointed ? 0x90603030 : 0x90000000 : pointed ? 0x80FFF2B0 : c.region.equals(worst) || use == Actions.Kind.TRANSPLANT && Vitals.get(subject, c.region + ".lost") > 0 ? 0x60FFA030 : 0x01000000;
            float area = 0;
            for (int i = 0; i < 4; i++) area += c.x[i] * c.y[(i + 1) % 4] - c.x[(i + 1) % 4] * c.y[i];
            // Only one way round is drawn.
            for (int i = 0; i < 4; i++) {
                int k = area < 0 ? i : 3 - i;
                out.addVertex(c.x[k], c.y[k], c.z).setColor(color);
            }
        }
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        for (var dot : step != null ? Set.<Map.Entry<Vector3f, Integer>>of() : dots.entrySet()) {
            var at = dot.getKey();
            boolean chosen = focus != null && focus.wound >= 0 && focus.wound == dot.getValue();
            // Not what is on the far side.
            if (cells.stream().anyMatch(c -> c.z > at.z + 6 && c.holds(at.x, at.y))) continue;
            int x = Math.round(at.x), y = Math.round(at.y), r = chosen ? 3 : 2;
            g.fill(x - r, y - r, x + r, y + r, 0xFF000000);
            g.fill(x - r + 1, y - r + 1, x + r - 1, y + r - 1, chosen ? 0xFFFFF2B0 : dot.getValue() < 0 ? 0xFFE05040 : 0xFFE0E0E0);
        }
        for (int i = 0; i < Math.min(9, choices.size()); i++) {
            String region = choices.get(i).region;
            int wound = choices.get(i).wound;
            var at = dots.entrySet().stream().filter(d -> wound >= 0 && d.getValue() == wound).map(d -> new float[] {d.getKey().x, d.getKey().y - 7}).findFirst().orElse(null);
            if (at == null) at = middle(region);
            if (at == null) continue;
            g.drawCenteredString(font, String.valueOf(i + 1), Math.round(at[0]), Math.round(at[1]) - 4, i == 0 ? 0xFFFFD870 : 0xFFFFFFFF);
        }
        if (step != null) return;
        for (var flag : Care.flags(subject)) {
            var at = middle(flag.region());
            if (at == null) continue;
            int x = Math.round(at[0]) + 6, y = Math.round(at[1]) - 5;
            // A pennant on a pin.
            g.fill(x - 1, y - 1, x + 8, y + 6, 0xFF000000);
            g.fill(x, y, x + 7, y + 5, Care.COLORS[flag.color()]);
            g.fill(x - 1, y + 6, x + 1, y + 11, 0xFFE0E0E0);
        }
        if (felt != null && middle(felt.region()) instanceof float[] at) {
            // Beside the number, not under it.
            int x = Math.round(at[0]) - 12, y = Math.round(at[1]), r = felt.rate() == 0 ? 3 : 3 + Math.round(throb * (felt.weak() ? 1 : 4));
            g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xFF000000);
            g.fill(x - r, y - r, x + r, y + r, felt.rate() == 0 ? 0xFF808080 : throb > 0.3f ? 0xFFFF5040 : 0xFFA02820);
        }
    }

    /** The middle of what is seen of a region, or null. */
    private float[] middle(String region) {
        float x = 0, y = 0;
        int n = 0;
        for (var c : cells) {
            if (!c.region.equals(region)) continue;
            x += (c.x[0] + c.x[2]) / 2;
            y += (c.y[0] + c.y[2]) / 2;
            n++;
        }
        return n == 0 ? null : new float[] {x / n, y / n};
    }

    private void text(GuiGraphics g) {
        int x = width - column() + 6, w = column() - 12, y = 8;
        List<Component> lines = new ArrayList<>();
        lines.add(title);
        lines.add(Component.translatable("realhumancraft.screen.item", held.isEmpty() ? Component.translatable("realhumancraft.hands") : held.getHoverName()));
        lines.add(CommonComponents.EMPTY);
        if (focus == null) lines.add(Component.translatable("realhumancraft.screen.point"));
        else {
            lines.add(name(focus));
            if (behind(focus.region)) lines.add(Component.translatable("realhumancraft.screen.noback"));
            else if (step == null && (focus.wound == -2 || choices().stream().noneMatch(c -> c.region.equals(focus.region)))) {
                lines.add(Component.translatable(held.isEmpty() ? "realhumancraft.screen.noHand" : "realhumancraft.screen.no"));
            }
            // What the fingers or the eyes of someone before found goes above what is merely seen.
            if (felt != null && felt.region().equals(focus.region)) {
                var said = Component.translatable("realhumancraft.screen.pulse");
                for (var word : felt.words()) said.append(said.getSiblings().isEmpty() ? " " : ", ").append(word);
                lines.add(said);
            }
            var flag = flag(focus.region);
            if (flag != null) {
                lines.add(Component.translatable("realhumancraft.colour." + Care.NAMES[flag.color()]).append(": ").append(flag.text()).append(" (" + flag.by() + ")"));
            }
            lines.addAll(seen(focus.region));
        }
        int at = 0;
        for (var line : lines) {
            int color = at == 0 ? 0xFFFFFFFF : focus != null && at == 3 ? 0xFFFFF2B0 : 0xFFC8C8C8;
            at++;
            if (line == CommonComponents.EMPTY) y += 6;
            else for (var row : font.split(line, w)) {
                if (y > height - 90) return;
                g.drawString(font, row, x, y, color);
                y += 10;
            }
        }
        String said = step != null ? "breakOff" : note != null ? "noteHelp" : "help";
        var options = minecraft.options;
        var help = font.split(Component.translatable("realhumancraft.screen." + said, ScreenKeys.name(ScreenKeys.NEXT),
                options.keyHotbarSlots[0].getTranslatedKeyMessage().copy().append("-").append(options.keyHotbarSlots[8].getTranslatedKeyMessage()),
                ScreenKeys.name(ScreenKeys.CHOOSE), ScreenKeys.name(ScreenKeys.AGAIN), ScreenKeys.name(ScreenKeys.UP), ScreenKeys.name(ScreenKeys.DOWN)), w);
        int top = height - 80 - help.size() * 10;
        for (var row : help) {
            if (top > y) g.drawString(font, row, x, top, 0xFF909090);
            top += 10;
        }
    }

    private Component name(Choice c) {
        var name = Injuries.name(c.region);
        if (c.wound < 0) return name;
        return name.append(", ").append(Component.translatable("realhumancraft.screen.arrow", c.wound + 1));
    }

    // --- Mouse and keys ------------------------------------------------------

    /** The choice under the mouse: a dot of an arrow goes before what is around it. */
    private Choice under(double x, double y) {
        if (x >= width - column()) return null;
        for (var dot : dots.entrySet()) {
            if (dot.getValue() < 0 || Math.abs(dot.getKey().x - x) > 4 || Math.abs(dot.getKey().y - y) > 4) continue;
            for (var c : choices()) if (c.wound == dot.getValue()) return c;
        }
        String region = pick(x, y);
        return region == null ? null : first(region);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (step != null) step.move(x, y);
        // While a note is written, its place does not move with the mouse.
        else if (note == null && under(x, y) instanceof Choice c) focus = c;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        moved = 0;
        if (step != null) {
            step.press(x, y, button);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (step != null) {
            step.move(x, y);
            return true;
        }
        if (getFocused() != null && x >= width - column()) return super.mouseDragged(x, y, button, dx, dy);
        moved += (float) (Math.abs(dx) + Math.abs(dy));
        if (button == 0) {
            turn += (float) dx * 0.02f;
            tilt = Math.clamp(tilt + (float) dy * 0.01f, -0.6f, 0.6f);
        } else pan((float) dx, (float) dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (step != null) {
            if (button == 0) step.release();
            return true;
        }
        // The button that opened this is let go of here too; only the left one chooses.
        if (note == null && button == 0 && moved < 3 && under(x, y) instanceof Choice c) choose(c);
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double down) {
        if (step != null) {
            step.scroll(down);
            return true;
        }
        zoom = Math.clamp(zoom * (float) Math.pow(1.15, down), 0.6f, 3);
        return true;
    }

    private void pan(float x, float y) {
        panX = Math.clamp(panX + x, -width / 2f, width / 2f);
        panY = Math.clamp(panY + y, -height, height);
    }

    private void focus(Choice c) {
        focus = c;
        var said = name(c).copy();
        for (var line : seen(c.region)) said.append(", ").append(line);
        minecraft.getNarrator().sayNow(said);
    }

    void choose(Choice c) {
        focus(c);
        // Dark: nothing happens.
        if (choices().stream().noneMatch(o -> o.region.equals(c.region) && o.wound == c.wound)) return;
        lastRegion = c.region;
        if (c.wound == PULSE) {
            PacketDistributor.sendToServer(new Care.Feel(subject.getId(), c.region));
            return;
        }
        var kind = held.isEmpty() ? Prosthetics.on(subject, c.region) ? Actions.Kind.UNTIE : Actions.Kind.RESET : use;
        // Read now: the server moves the chosen arrow to the end of the list.
        out = way();
        boolean steps = Actions.stepped(kind, subject, c.region);
        send(hand, subject, c.region, c.wound, steps);
        if (!steps) {
            onClose();
            return;
        }
        step = kind == Actions.Kind.TRANSPLANT ? Steps.transplant(ClientConfig.SIMPLE_STEPS.get(), shake()) : new Steps(kind, ClientConfig.SIMPLE_STEPS.get(), shake());
        step.tweezers = held.is(Things.TWEEZERS);
        renderables.forEach(r -> ((AbstractWidget) r).visible = false);
        felt = null;
        // Only the drawn hand counts, which shakes.
        GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (step != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) onClose();
            else step.key(key, scan);
            return true;
        }
        if (note != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) closeNote();
            else if (ScreenKeys.is(ScreenKeys.CHOOSE, key, scan)) pin(focus.region, color);
            else if (ScreenKeys.is(ScreenKeys.UP, key, scan) || ScreenKeys.is(ScreenKeys.DOWN, key, scan)) colour((Button) editor.get(1), ScreenKeys.is(ScreenKeys.UP, key, scan) ? 1 : -1);
            else return super.keyPressed(key, scan, modifiers);
            return true;
        }
        var choices = choices();
        // Every key here is the player's to change in Controls (ScreenKeys); the numbers are the hotbar's.
        int number = ScreenKeys.number(key, scan);
        if (ScreenKeys.is(ScreenKeys.NEXT, key, scan) && !choices.isEmpty()) {
            int at = choices.indexOf(focus), step = hasShiftDown() ? -1 : 1;
            focus(choices.get(at < 0 ? 0 : Math.floorMod(at + step, choices.size())));
        } else if (ScreenKeys.is(ScreenKeys.CHOOSE, key, scan) && focus != null) choose(focus);
        else if (number >= 0) {
            if (number < choices.size()) choose(choices.get(number));
        } else if (ScreenKeys.is(ScreenKeys.AGAIN, key, scan)) choices.stream().filter(c -> c.region.equals(lastRegion)).findFirst().ifPresent(this::choose);
        else if (ScreenKeys.is(ScreenKeys.TURN_ROUND, key, scan)) turnRound();
        else if (ScreenKeys.is(ScreenKeys.TURN_OVER, key, scan)) turnOver();
        else if (ScreenKeys.is(ScreenKeys.MARK, key, scan) && focus != null) {
            write();
            swallow = true;
        }
        else if (ScreenKeys.is(ScreenKeys.RESET, key, scan)) reset();
        else if (ScreenKeys.is(ScreenKeys.HIDE, key, scan)) hidden = !hidden;
        else if (ScreenKeys.is(ScreenKeys.LEFT, key, scan)) pan(-10, 0);
        else if (ScreenKeys.is(ScreenKeys.RIGHT, key, scan)) pan(10, 0);
        else if (ScreenKeys.is(ScreenKeys.UP, key, scan)) pan(0, -10);
        else if (ScreenKeys.is(ScreenKeys.DOWN, key, scan)) pan(0, 10);
        else if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) onClose();
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    // --- Without clothes -------------------------------------------------------

    /** The second layer of the skin comes off with the armour; the renderer puts it back the next time. */
    static void onPlayer(RenderPlayerEvent.Pre e) {
        if (!bare) return;
        PlayerModel<?> m = e.getRenderer().getModel();
        m.hat.visible = m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
    }
}
