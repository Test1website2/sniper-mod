package com.neonsniper.client;

import org.lwjgl.glfw.GLFW;

import com.neonsniper.NeonSniperMod;
import com.neonsniper.Payloads;
import com.neonsniper.ProneManager;
import com.neonsniper.SniperConfig;
import com.neonsniper.SniperRifleItem;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class NeonSniperClient implements ClientModInitializer {
    private static KeyBinding reloadKey, proneKey, zoomInKey, zoomOutKey;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(NeonSniperMod.MOD_ID, "controls"));
        reloadKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.neonsniper.reload", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, category));
        proneKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.neonsniper.prone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        zoomInKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.neonsniper.zoom_in", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, category));
        zoomOutKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.neonsniper.zoom_out", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, category));

        // START of the tick: we get to consume attack / use presses before vanilla turns them into
        // block breaking, placing or interactions.
        ClientTickEvents.START_CLIENT_TICK.register(NeonSniperClient::onTick);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.State.ID, (payload, ctx) -> {
            ClientState.reloadLeft = payload.reloadTicks();
            if (ClientState.scoped != payload.scoped()) {
                ClientState.scoped = payload.scoped();
                ClientState.scopeTicks = 0;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Tracer.ID,
                (payload, ctx) -> spawnTracer(ctx.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.ProneSync.ID,
                (payload, ctx) -> ProneManager.set(payload.player(), payload.prone()));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Glint.ID, (payload, ctx) -> {
            ClientState.addGlint(payload.x(), payload.y(), payload.z(), payload.intensity());
            MinecraftClient mc = ctx.client();
            for (int i = 0; i < 3; i++) {
                mc.particleManager.addParticle(ParticleTypes.END_ROD,
                        payload.x() + (Math.random() - 0.5) * 0.2, payload.y() + (Math.random() - 0.5) * 0.2,
                        payload.z() + (Math.random() - 0.5) * 0.2, 0, 0, 0);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.resetAll();
            ProneManager.clear();
        });

        // hide the vanilla crosshair behind the scope reticle, draw our overlay before chat
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (context, tickCounter) -> {
            if (!ClientState.overlayActive()) original.render(context, tickCounter);
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                Identifier.of(NeonSniperMod.MOD_ID, "scope_overlay"), ScopeHud::render);
    }

    // ===================================================================== per-tick input
    private static void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            ClientState.resetAll();
            return;
        }

        if (ClientState.cooldown > 0) ClientState.cooldown--;
        if (ClientState.reloadLeft > 0) ClientState.reloadLeft--;
        ClientState.GLINTS.removeIf(g -> --g.life <= 0);

        // ---- prone / crawl (works with or without the rifle)
        while (proneKey.wasPressed()) {
            setProne(player, !ProneManager.isProne(player));
        }
        if (ProneManager.isProne(player) && (client.options.jumpKey.isPressed() || player.isSprinting())) {
            setProne(player, false);
        }

        boolean holding = player.getMainHandStack().getItem() instanceof SniperRifleItem;
        if (!holding || client.currentScreen != null) {
            if (ClientState.scoped) setScoped(false, true);
            ClientState.scopeTicks = 0;
            return;
        }

        if (ClientState.scoped && (ClientState.reloadLeft > 0 || player.isSprinting())) {
            setScoped(false, true);
        }
        ClientState.scopeTicks = ClientState.scoped ? ClientState.scopeTicks + 1 : 0;

        while (reloadKey.wasPressed()) ClientPlayNetworking.send(new Payloads.Reload());
        while (zoomInKey.wasPressed()) adjustZoom(1);
        while (zoomOutKey.wasPressed()) adjustZoom(-1);

        GameOptions options = client.options;
        while (options.useKey.wasPressed()) {                 // right click = toggle scope
            if (ClientState.reloadLeft <= 0 && !player.isSprinting()) setScoped(!ClientState.scoped, true);
        }
        options.useKey.setPressed(false);
        while (options.attackKey.wasPressed()) {              // left click = shoot
            tryFire(client, player);
        }
        options.attackKey.setPressed(false);

        applyRecoil(player);
    }

    private static void tryFire(MinecraftClient client, ClientPlayerEntity player) {
        if (ClientState.reloadLeft > 0 || ClientState.cooldown > 0) return;
        ItemStack stack = player.getMainHandStack();
        if (SniperRifleItem.getAmmo(stack) <= 0) {            // empty mag -> reload (ammo is unlimited)
            ClientPlayNetworking.send(new Payloads.Reload());
            return;
        }
        ClientPlayNetworking.send(new Payloads.Fire(player.getYaw(), player.getPitch()));
        ClientState.cooldown = SniperConfig.FIRE_COOLDOWN;

        // gentle recoil, steadier when scoped in or prone
        float mul = (ClientState.overlayActive() ? 0.75f : 1.0f) * (ProneManager.isProne(player) ? 0.5f : 1.0f);
        ClientState.recoilPitch += SniperConfig.RECOIL_PITCH * mul;
        ClientState.recoilYaw += (float) (Math.random() - 0.5) * 2f * SniperConfig.RECOIL_YAW * mul;
    }

    private static void applyRecoil(ClientPlayerEntity player) {
        if (Math.abs(ClientState.recoilPitch) < 0.001f && Math.abs(ClientState.recoilYaw) < 0.001f) return;
        float dp = ClientState.recoilPitch * 0.45f;
        float dy = ClientState.recoilYaw * 0.45f;
        ClientState.recoilPitch -= dp;
        ClientState.recoilYaw -= dy;
        player.setPitch(MathHelper.clamp(player.getPitch() - dp, -90f, 90f));
        player.setYaw(player.getYaw() + dy);
    }

    private static void setScoped(boolean scoped, boolean notify) {
        if (ClientState.scoped == scoped) return;
        ClientState.scoped = scoped;
        ClientState.scopeTicks = 0;
        if (notify) ClientPlayNetworking.send(new Payloads.Scope(scoped));
    }

    public static void adjustZoom(int dir) {
        int max = SniperConfig.ZOOM_LEVELS.length - 1;
        int next = MathHelper.clamp(ClientState.zoomIndex + dir, 0, max);
        if (next == ClientState.zoomIndex) return;
        ClientState.zoomIndex = next;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && mc.player != null) {
            mc.world.playSound(mc.player, mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.PLAYERS, 0.4f, 1.8f);
        }
    }

    private static void setProne(ClientPlayerEntity player, boolean prone) {
        ProneManager.set(player.getUuid(), prone);            // instant local feedback
        ClientPlayNetworking.send(new Payloads.Prone(prone)); // server confirms + tells everyone
    }

    // ===================================================================== blue tail
    private static void spawnTracer(MinecraftClient client, Payloads.Tracer t) {
        Vec3d a = new Vec3d(t.sx(), t.sy(), t.sz());
        Vec3d b = new Vec3d(t.ex(), t.ey(), t.ez());
        double length = a.distanceTo(b);
        if (length < 0.01) return;
        Vec3d dir = b.subtract(a).multiply(1.0 / length);

        boolean own = client.player != null && client.player.getId() == t.shooterId();
        Vec3d eye = client.player != null ? client.player.getEyePos() : Vec3d.ZERO;

        DustParticleEffect outer = new DustParticleEffect(0x2E9BFF, 1.6f);   // electric blue body
        DustParticleEffect core = new DustParticleEffect(0x9BF3FF, 0.7f);    // bright cyan core
        for (double d = 0; d < length; d += 0.8) {
            Vec3d p = a.add(dir.multiply(d));
            if (own && p.squaredDistanceTo(eye) < 9.0) continue;             // keep your own scope view clear
            client.particleManager.addParticle(outer, p.x, p.y, p.z, 0, 0, 0);
            client.particleManager.addParticle(core, p.x, p.y, p.z, 0, 0, 0);
        }
    }
}
