package dev.localaiscanner;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class AssistantScreen extends Screen {
    private TextFieldWidget queryInput;
    private List<ScannerEngine.Marker> results = List.of();
    private String message = "Enter a query: find chest, find furnace, find base, storage, work";
    private int scroll;

    public AssistantScreen() {
        super(Text.literal("Local AI Scanner"));
    }

    @Override
    protected void init() {
        int left = width / 2 - 165;
        int top = height / 2 - 112;

        queryInput = new TextFieldWidget(textRenderer, left + 14, top + 62, 250, 20, Text.literal("Local query"));
        queryInput.setMaxLength(80);
        queryInput.setPlaceholder(Text.literal("find chest / find base / furnace"));
        addDrawableChild(queryInput);

        addDrawableChild(ButtonWidget.builder(Text.literal("Search"), button -> search())
                .dimensions(left + 270, top + 62, 46, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Show activity"), button -> {
            queryInput.setText("find base");
            search();
        }).dimensions(left + 14, top + 88, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Clear filter"), button -> {
            queryInput.setText("");
            search();
        }).dimensions(left + 120, top + 88, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Close"), button -> close())
                .dimensions(left + 222, top + 88, 94, 20).build());
        setInitialFocus(queryInput);
    }

    private void search() {
        results = LocalAiScannerClient.SCANNER.search(queryInput.getText(), client);
        message = results.isEmpty()
                ? "No matches yet. Explore nearby or wait for the incremental scan."
                : "Found " + results.size() + " local result(s). Red boxes mark matching points.";
        scroll = 0;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int left = width / 2 - 165;
        int top = height / 2 - 112;
        context.fill(left, top, left + 330, top + 224, 0xF0101929);
        context.drawBorder(left, top, 330, 224, 0xFF35BDF4);
        context.fill(left + 1, top + 1, left + 329, top + 27, 0xFF183653);
        context.drawTextWithShadow(textRenderer, "LOCAL AI  /  AREA ASSISTANT", left + 12, top + 9, 0xFF65DFFF);
        context.drawTextWithShadow(textRenderer, "Local heuristic search · no cloud AI · client-side only", left + 14, top + 39, 0xFFD5E4F2);
        context.drawTextWithShadow(textRenderer, LocalAiScannerClient.SCANNER.status(), left + 14, top + 116, 0xFFB5C8DA);
        context.drawTextWithShadow(textRenderer, message, left + 14, top + 135, 0xFFFFFF70);

        int rowY = top + 155;
        if (results.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "Results will appear here after a search.", left + 14, rowY, 0xFF9EADBF);
        } else {
            for (int i = scroll; i < Math.min(results.size(), scroll + 4); i++) {
                ScannerEngine.Marker marker = results.get(i);
                String blockName = marker.block().getName().getString();
                String row = blockName + "  ·  score " + marker.score() + "  ·  "
                        + marker.pos().getX() + ", " + marker.pos().getY() + ", " + marker.pos().getZ();
                context.drawTextWithShadow(textRenderer, row, left + 14, rowY, 0xFFFF7777);
                rowY += 13;
            }
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            close();
            return true;
        }
        if (keyCode == 257 && queryInput != null && queryInput.isFocused()) {
            search();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll = Math.max(0, Math.min(Math.max(0, results.size() - 4), scroll + (verticalAmount < 0 ? 1 : -1)));
        return true;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(null);
    }
}
