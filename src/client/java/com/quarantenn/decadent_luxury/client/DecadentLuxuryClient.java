package com.quarantenn.decadent_luxury.client;

import com.quarantenn.decadent_luxury.inn.InnOwnerGuiNetworking;
import com.quarantenn.decadent_luxury.inn.InnBalanceNetworking;
import com.quarantenn.decadent_luxury.inn.InnMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.UUID;

public class DecadentLuxuryClient implements ClientModInitializer {
    private static KeyBinding ownerGuiKey;
    private static UUID ownerInnId;
    private static Long ownerBalance;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(InnMod.INN_STAFF, InnStaffEntityRenderer::new);
        EntityRendererRegistry.register(InnMod.INN_GUEST, InnGuestEntityRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(InnOwnerGuiNetworking.OpenScreenPayload.ID, (payload, context) ->
                context.client().execute(() -> context.client().setScreen(new InnOwnerScreen(payload.innId(), payload.innName(), payload.balance(), payload.open(), payload.rooms(), payload.groups()))));
        ClientPlayNetworking.registerGlobalReceiver(InnBalanceNetworking.BalancePayload.ID, (payload, context) ->
                context.client().execute(() -> updateOwnerBalance(context.client(), payload)));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, InnMod.id("owner_balance"), (context, tickCounter) -> {
            if (ownerBalance == null) return;
            var client = MinecraftClient.getInstance();
            var text = Text.literal("客棧存款：" + ownerBalance + " 枚銀兩");
            var x = (context.getScaledWindowWidth() - client.textRenderer.getWidth(text)) / 2;
            context.drawTextWithShadow(client.textRenderer, text, x, 8, 0xFFFFFFFF);
        });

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

    private static void updateOwnerBalance(MinecraftClient client, InnBalanceNetworking.BalancePayload payload) {
        if (payload.innId() == null) {
            ownerInnId = null;
            ownerBalance = null;
            return;
        }
        if (payload.innId().equals(ownerInnId) && ownerBalance != null && payload.balance() > ownerBalance && client.player != null)
            client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7F, 1.15F);
        ownerInnId = payload.innId();
        ownerBalance = payload.balance();
    }
}
