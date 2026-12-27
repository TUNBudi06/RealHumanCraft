package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;

/** What the last examination found. Nobody knows more about their own body than this and what they feel. */
record Exam(long time, Map<String, Float> state) {
    private static final Codec<Exam> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("time").forGetter(Exam::time), Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("state").forGetter(Exam::state)).apply(i, Exam::new));
    static final AttachmentType<Exam> LAST = AttachmentType.builder(() -> new Exam(0, Map.of())).serialize(Save.numbered(CODEC))
            .sync((body, to) -> body == to, ByteBufCodecs.fromCodec(CODEC)).build();

    /** Writes down how a body is right now. Doctors and their tools will call this too. */
    static void of(Player body) {
        body.setData(LAST, new Exam(body.level().getGameTime(), new HashMap<>(Injuries.of(body))));
    }

    static List<Component> lines(Player body) {
        List<Component> lines = new ArrayList<>();
        body.getExistingData(LAST).ifPresentOrElse(e -> {
            lines.add(Component.translatable("realhumancraft.exam", Math.max(0, body.level().getGameTime() - e.time) / 1200));
            lines.addAll(Vitals.describe(e.state, true));
            lines.addAll(Injuries.describe(e.state));
        }, () -> lines.add(Component.translatable("realhumancraft.exam.none")));
        return lines;
    }
}
