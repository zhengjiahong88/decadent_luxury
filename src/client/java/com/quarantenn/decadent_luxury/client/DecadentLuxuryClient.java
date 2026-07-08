package com.quarantenn.decadent_luxury.client;

import com.quarantenn.decadent_luxury.inn.InnOwnerGuiNetworking;
import com.quarantenn.decadent_luxury.inn.InnMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

public class DecadentLuxuryClient implements ClientModInitializer {
    private static KeyBinding ownerGuiKey;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(InnMod.INN_STAFF, InnStaffEntityRenderer::new);
        EntityRendererRegistry.register(InnMod.INN_GUEST, InnGuestEntityRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(InnOwnerGuiNetworking.OpenScreenPayload.ID, (payload, context) ->
                context.client().execute(() -> context.client().setScreen(new InnOwnerScreen(payload.innId(), payload.innName(), payload.balance(), payload.open(), payload.rooms(), payload.groups()))));

        ownerGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.decadent_luxury.owner_gui",
                InputUtil.Type.KEYSYM,
                InputUtil.GLFW_KEY_I,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (ownerGuiKey.wasPressed()) {
                if (client.player == null) return;
                if (!ClientPlayNetworking.canSend(InnOwnerGuiNetworking.OpenRequestPayload.ID)) {
                    client.player.sendMessage(Text.literal("伺服器尚未開啟客棧帳冊。"), false);
                    return;
                }
                ClientPlayNetworking.send(new InnOwnerGuiNetworking.OpenRequestPayload());
            }
        });
    }
}
