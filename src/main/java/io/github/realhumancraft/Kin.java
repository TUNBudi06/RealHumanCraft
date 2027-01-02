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

    /** Whether the one is the other's partner, parent or child. */
    static boolean family(LivingEntity one, LivingEntity other) {
        if (!one.hasData(KIN)) return false;
        var kin = one.getData(KIN);
        var id = other.getStringUUID();
        return kin.partner.equals(id) || kin.parents.contains(id) || kin.children.contains(id);
    }
}
