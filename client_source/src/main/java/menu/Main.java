package menu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class Main implements ClientModInitializer {
    static final class Module {
        final String name, category; boolean on;
        Module(String n, String c) { name = n; category = c; }
    }
    static final List<Module> MODULES = new ArrayList<>();
    static Module add(String n, String c) { Module m = new Module(n, c); MODULES.add(m); return m; }
    static final Module AURA = add("Mob Aura", "Combat"), FLY = add("Fly", "Movement"),
        SPEED = add("Speed", "Movement"), JUMP = add("Jump Boost", "Movement"),
        NOFALL = add("No Fall", "Player"), HASTE = add("Fast Mine", "Player"),
        BRIGHT = add("Fullbright", "Visual"), ESP = add("Mob ESP", "Visual");
    private boolean wasDown, wasFlying;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        // Singleplayer only: does nothing on servers or LAN-published worlds
        if (mc.player == null || server == null || server.isPublished()) return;

        boolean down = GLFW.glfwGetKey(mc.getWindow().handle(), GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (down && !wasDown && mc.screen == null) mc.setScreen(new MenuScreen());
        wasDown = down;

        var player = mc.player;
        if (FLY.on) { player.getAbilities().mayfly = true; wasFlying = true; }
        else if (wasFlying) {
            boolean keep = player.isCreative() || player.isSpectator();
            player.getAbilities().mayfly = keep;
            if (!keep) player.getAbilities().flying = false;
            wasFlying = false;
        }

        if (AURA.on && mc.screen == null && player.getAttackStrengthScale(0) >= 1) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof Enemy && e instanceof LivingEntity l && l.isAlive() && player.distanceTo(e) < 4) {
                    mc.gameMode.attack(player, e);
                    player.swing(InteractionHand.MAIN_HAND);
                    break;
                }
            }
        }

        UUID id = player.getUUID();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null) return;
            if (NOFALL.on || FLY.on) sp.resetFallDistance();
            if (SPEED.on) sp.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 3, false, false));
            if (JUMP.on) sp.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 40, 2, false, false));
            if (HASTE.on) sp.addEffect(new MobEffectInstance(MobEffects.HASTE, 40, 3, false, false));
            if (BRIGHT.on) sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
            if (ESP.on) for (LivingEntity l : sp.level().getEntitiesOfClass(LivingEntity.class,
                    sp.getBoundingBox().inflate(48), x -> x instanceof Enemy))
                l.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
        });
    }
}
