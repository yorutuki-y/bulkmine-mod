package com.example.bulkmine.client;

import com.example.bulkmine.AreaSize;
import com.example.bulkmine.BulkMine;
import com.example.bulkmine.RangeToolItem;
import com.example.bulkmine.Shape;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class BulkMineClient implements ClientModInitializer {
    private static KeyBinding activateKey;
    private static Shape shape = Shape.VEIN;
    private static AreaSize size = AreaSize.DEFAULT;

    private static boolean sentActive = false;
    private static Shape sentShape = null;
    private static AreaSize sentSize = null;

    @Override
    public void onInitializeClient() {
        activateKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bulkmine.activate", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.bulkmine"));
        size = ClientConfig.load();
        RangeToolItem.openScreen = () -> MinecraftClient.getInstance().setScreen(new RangeScreen(size));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            sentActive = false;
            sentShape = null;
            sentSize = null;
        });
        ClientTickEvents.END_CLIENT_TICK.register(BulkMineClient::tick);
        WorldRenderEvents.LAST.register(Highlight::render);
    }

    static void setSize(AreaSize newSize) {
        size = newSize;
        ClientConfig.save(size);
    }

    /** ホイール操作。一括破壊キーを押しているときは形を切り替えて true を返す。 */
    public static boolean onScroll(double amount) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (amount == 0 || client.player == null || client.currentScreen != null) return false;
        if (!activateKey.isPressed()) return false;

        shape = Shape.byIndex(shape.ordinal() + (amount > 0 ? -1 : 1));
        showStatus(client);
        return true;
    }

    private static void showStatus(MinecraftClient client) {
        Text name = Text.translatable(shape.translationKey());
        if (shape == Shape.AREA) {
            name = name.copy().append(" " + size);
        }
        client.player.sendMessage(Text.translatable("bulkmine.message.shape", name), true);
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null) {
            Highlight.clear();
            return;
        }

        boolean active = activateKey.isPressed();
        if (active) {
            Highlight.update(client, shape, size);
            if (!sentActive) showStatus(client);
        } else {
            Highlight.clear();
        }

        if ((active != sentActive || shape != sentShape || !size.equals(sentSize))
                && ClientPlayNetworking.canSend(BulkMine.STATE_PACKET)) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeBoolean(active);
            buf.writeVarInt(shape.ordinal());
            buf.writeVarInt(size.width());
            buf.writeVarInt(size.height());
            buf.writeVarInt(size.depth());
            ClientPlayNetworking.send(BulkMine.STATE_PACKET, buf);
            sentActive = active;
            sentShape = shape;
            sentSize = size;
        }
    }
}
