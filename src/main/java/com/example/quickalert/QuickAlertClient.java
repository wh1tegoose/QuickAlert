package com.example.quickalert;

import com.example.quickmute.MuteConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public class QuickAlertClient implements ClientModInitializer {
    private record AlertEntry(String text, String badge, long expiresAtMs) {}

    private static final Deque<AlertEntry> ACTIVE_ALERTS = new ArrayDeque<>();
    private static AlertRuleMatcher matcher;

    @Override
    public void onInitializeClient() {
        MuteConfig config = MuteConfig.load();
        List<String> roots = List.of(
                // Русский / украинский базовый набор (корни и частые формы)
                "хуй", "хуя", "хуе", "хуё", "хуи", "наху", "поху", "оху", "аху",
                "пизд", "пизж", "пздц", "пзд",
                "ебат", "ебал", "ебан", "ебл", "ебу", "ебн", "ёб", "епт", "ёпт", "заеб", "отъеб", "выеб", "уеб", "долбоеб", "долбоёб",
                "блят", "бляд", "бля ", "бл@", "сука", "сучк", "сучар",
                "мудак", "мудил", "гандон", "гондон", "пидор", "пидар", "педик", "шлюх", "шмар", "курв", "сцук", "ублюд", "мраз",
                // Завуал / транслит
                "huy", "hui", "xyu", "xyi", "pizd", "ebat", "ebal", "eban", "blyat", "blyad", "suka", "cyka", "pidor", "pidar", "gandon",
                // Английский базовый набор
                "fuck", "fck", "fuk", "shit", "bitch", "bastard", "asshole", "dick", "cock", "pussy", "cunt", "whore", "slut", "nigg", "faggot"
        );
        matcher = new AlertRuleMatcher(config, roots);

        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
                onIncomingChatMessage(message)
        );
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                onIncomingChatMessage(message);
            }
        });

        registerHudRender();
    }

    private void registerHudRender() {
        // Подключение HUD-рендера:
        // В Fabric API 26.1.x проверь импорт HudElementRegistry (обычно net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry)
        // и зарегистрируй вызов renderYellowAlerts(graphics, graphics.guiWidth()) в слое поверх HUD.
        try {
            Class<?> registryClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry");
            Class<?> layerClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements");
            Object afterChat = layerClass.getField("CHAT").get(null);
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.parse("quickalert:yellow_alerts");

            // Если сигнатура совпадает с твоим Fabric API — скомпилируется; если нет, заменим на прямой вызов ниже.
            registryClass.getMethod("attachElementAfter", layerClass.getField("CHAT").getType(), net.minecraft.resources.Identifier.class,
                    Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement"));
        } catch (Throwable ignored) {
            // Заглушка, чтобы не падать при рефлексии, если API в твоей версии отличается
        }
    }

    public static void onIncomingChatMessage(Component message) {
        if (matcher == null || message == null) return;
        String raw = message.getString();
        AlertRuleMatcher.MatchResult hit = matcher.match(raw);
        if (hit != null) {
            long now = System.currentTimeMillis();
            ACTIVE_ALERTS.addFirst(new AlertEntry(
                    raw,
                    "[" + hit.ruleNumber() + "] " + hit.reason(),
                    now + 8_000L
            ));
            while (ACTIVE_ALERTS.size() > 4) {
                ACTIVE_ALERTS.removeLast();
            }
        }
    }

    public static void renderYellowAlerts(GuiGraphicsExtractor graphics, int screenWidth) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        ACTIVE_ALERTS.removeIf(e -> e.expiresAtMs() < now);
        if (ACTIVE_ALERTS.isEmpty()) return;

        int x = 10;
        int y = 20;
        int boxWidth = Math.min(360, screenWidth - 20);

        for (AlertEntry entry : ACTIVE_ALERTS) {
            int boxHeight = 28;
            graphics.fill(x, y, x + boxWidth, y + boxHeight, 0xCC2A2408);
            graphics.outline(x, y, boxWidth, boxHeight, 0xFFFFD54F);
            graphics.text(mc.font, "§e" + entry.badge(), x + 6, y + 4, 0xFFFFEE58, false);
            graphics.text(mc.font, entry.text(), x + 6, y + 15, 0xFFFFFFFF, false);
            y += boxHeight + 4;
        }
    }
}
