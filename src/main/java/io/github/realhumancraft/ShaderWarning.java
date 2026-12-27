package io.github.realhumancraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Says once that a shader pack asks too much of this computer. Nothing is switched off unless the player wants it. */
final class ShaderWarning extends Screen {
    private static boolean shown;

    ShaderWarning() {
        super(text("title"));
    }

    static void tick(Minecraft mc) {
        if (shown || mc.screen != null || !ClientConfig.SHADER_WARNING.get() || !Shaders.tooHeavy()) return;
        shown = true;
        mc.setScreen(new ShaderWarning());
    }

    static void forget() {
        shown = false;
    }

    @Override
    protected void init() {
        var all = LinearLayout.vertical().spacing(6);
        all.defaultCellSetting().alignHorizontallyCenter();
        all.addChild(new StringWidget(title, font));
        var card = Hardware.MEMORY > 0 ? Hardware.RENDERER + " (" + Hardware.MEMORY + " MB)" : Hardware.RENDERER;
        all.addChild(new MultiLineTextWidget(Component.translatable("realhumancraft.shaders.why", card), font).setMaxWidth(300).setCentered(true));
        all.addChild(button("off", Shaders::switchOff));
        all.addChild(button("keep", () -> {}));
        all.addChild(button("never", () -> {
            ClientConfig.SHADER_WARNING.set(false);
            ClientConfig.SPEC.save();
        }));
        all.arrangeElements();
        FrameLayout.centerInRectangle(all, getRectangle());
        all.visitWidgets(this::addRenderableWidget);
    }

    private Button button(String key, Runnable action) {
        return Button.builder(text(key), b -> {
            action.run();
            onClose();
        }).width(200).build();
    }

    private static Component text(String key) {
        return Component.translatable("realhumancraft.shaders." + key);
    }
}
