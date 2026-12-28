package com.example.quickalert;

import com.example.quickmute.MuteConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class AlertRuleMatcher {
    private static final Pattern COLOR_CODES = Pattern.compile("(?i)[§&][0-9a-fk-orx]");

    public record MatchResult(String ruleNumber, String reason, String matchedToken) {}

    private final List<MuteConfig.MuteRule> muteRules;
    private final List<String> profanityRoots;

    public AlertRuleMatcher(MuteConfig config, List<String> profanityRoots) {
        this.muteRules = new ArrayList<>();
        if (config != null && config.rules != null) {
            for (MuteConfig.MuteRule r : config.rules) {
                if ("mute".equalsIgnoreCase(r.type)) {
                    this.muteRules.add(r);
                }
            }
        }
        this.profanityRoots = profanityRoots != null ? profanityRoots : List.of();
    }

    public MatchResult match(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return null;
        }
        String plain = COLOR_CODES.matcher(rawMessage).replaceAll("").toLowerCase(Locale.ROOT);

        // 1. Проверка корней мата / завуала (пункт 2.2 из MuteConfig)
        for (String root : profanityRoots) {
            if (root != null && !root.isBlank() && plain.contains(root.toLowerCase(Locale.ROOT))) {
                MuteConfig.MuteRule rule22 = findRule("2.2");
                return new MatchResult(
                        rule22 != null ? rule22.number : "2.2",
                        rule22 != null ? rule22.reason : "Нецензурная лексика / завуал. мат",
                        root
                );
            }
        }

        // 2. Простые эвристики под остальные mute-правила из конфига
        if (containsAny(plain, "дискорд", "discord", "tg", "telegram", "сервер", "ip ", "aternos", "mine")) {
            MuteConfig.MuteRule rule = findRule("2.8");
            if (rule != null) return new MatchResult(rule.number, rule.reason, "проект");
        }
        if (containsAny(plain, "куплю", "продам", "за реал", "рубл", "funpay", "плиз", "дай денег", "кинь рес")) {
            MuteConfig.MuteRule rule = findRule("2.14");
            if (rule != null) return new MatchResult(rule.number, rule.reason, "торговля/попрошайничество");
        }

        return null;
    }

    private MuteConfig.MuteRule findRule(String number) {
        for (MuteConfig.MuteRule r : muteRules) {
            if (number.equals(r.number)) return r;
        }
        return null;
    }

    private static boolean containsAny(String text, String... needles) {
        for (String n : needles) {
            if (text.contains(n)) return true;
        }
        return false;
    }
}
