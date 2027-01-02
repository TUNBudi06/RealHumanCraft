package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * A villager's family, by UUID: its partner ("" for none), its parents and its children. Made when a child is
 * born; kept after death, so that the family of the dead can still be told. Stage 8, ground for 2742 and 2745.
 */
public record Kin(String partner, List<String> parents, List<String> children) {
    static final Codec<Kin> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("partner").forGetter(Kin::partner),
            Codec.STRING.listOf().fieldOf("parents").forGetter(Kin::parents), Codec.STRING.listOf().fieldOf("children").forGetter(Kin::children)).apply(i, Kin::new));
    static final Kin NONE = new Kin("", List.of(), List.of());
    static final AttachmentType<Kin> KIN = AttachmentType.builder(() -> NONE).serialize(CODEC).copyOnDeath().build();
    private static final int CHILDREN_MOST = 16;

    /** Two villagers had a child: it is theirs, and they are partners. */
    public static void born(AbstractVillager a, AbstractVillager b, AbstractVillager child) {
        child.setData(KIN, new Kin("", List.of(a.getStringUUID(), b.getStringUUID()), List.of()));
        for (var parent : List.of(a, b)) {
            var was = parent.getData(KIN);
            var children = new ArrayList<>(was.children);
            children.add(child.getStringUUID());
            while (children.size() > CHILDREN_MOST) children.removeFirst();
            parent.setData(KIN, new Kin((parent == a ? b : a).getStringUUID(), was.parents, children));
        }
    }

    /**
     * What a dead villager carried goes to its family (2745): its partner first, then its children, then its
     * parents, the first of them alive within 64 blocks. How many stacks were passed on.
     */
    static int inherit(AbstractVillager dead) {
        if (!(dead instanceof net.minecraft.world.entity.npc.Villager v) || !dead.hasData(KIN) || !(dead.level() instanceof net.minecraft.server.level.ServerLevel level)) return 0;
        var kin = dead.getData(KIN);
        var heirs = new ArrayList<String>();
        if (!kin.partner.isEmpty()) heirs.add(kin.partner);
        heirs.addAll(kin.children);
        heirs.addAll(kin.parents);
        for (var id : heirs) {
            if (!(level.getEntity(java.util.UUID.fromString(id)) instanceof net.minecraft.world.entity.npc.Villager heir) || !heir.isAlive() || heir.distanceTo(dead) > 64) continue;
            house(v, heir);
            int passed = 0;
            var pockets = v.getInventory();
            for (int i = 0; i < pockets.getContainerSize(); i++) {
                var stack = pockets.getItem(i);
                if (stack.isEmpty()) continue;
                var left = heir.getInventory().addItem(stack.copy());
                pockets.setItem(i, left);
                if (left.getCount() < stack.getCount()) passed++;
            }
            return passed;
        }
        return 0;
    }

    /**
     * The dead one's bed goes to the heir, if the heir has none (2745): the game's claim on it is moved, and taken
     * off the dead one so that its death does not free it. True if it moved.
     */
    static boolean house(net.minecraft.world.entity.npc.Villager dead, net.minecraft.world.entity.npc.Villager heir) {
        var home = net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME;
        var at = dead.getBrain().getMemory(home);
        if (at.isEmpty() || heir.getBrain().hasMemoryValue(home) || !(dead.level() instanceof net.minecraft.server.level.ServerLevel level) || at.get().dimension() != level.dimension()) return false;
        var pos = at.get().pos();
        var poi = level.getPoiManager();
        if (!poi.existsAtPosition(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME, pos)) return false;
        poi.release(pos);
        dead.getBrain().eraseMemory(home);
        var taken = poi.take(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME), (h, p) -> p.equals(pos), pos, 1);
        taken.ifPresent(p -> heir.getBrain().setMemory(home, net.minecraft.core.GlobalPos.of(level.dimension(), p)));
        return taken.isPresent();
    }

    /** Whether the one is the other's partner, parent or child. */
    static boolean family(LivingEntity one, LivingEntity other) {
        if (!one.hasData(KIN)) return false;
        var kin = one.getData(KIN);
        var id = other.getStringUUID();
        return kin.partner.equals(id) || kin.parents.contains(id) || kin.children.contains(id);
    }
}
