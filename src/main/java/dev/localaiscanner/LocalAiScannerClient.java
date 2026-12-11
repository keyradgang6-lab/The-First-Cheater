package dev.localaiscanner;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class LocalAiScannerClient implements ClientModInitializer {
    public static final ScannerEngine SCANNER = new ScannerEngine();
    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.local_ai_scanner.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.local_ai_scanner"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen instanceof AssistantScreen) {
                    client.setScreen(null);
                } else if (client.player != null) {
                    client.setScreen(new AssistantScreen());
                }
            }
            SCANNER.tick(client);
        });

        WorldRenderEvents.LAST.register(SCANNER::renderHighlights);
    }
}
