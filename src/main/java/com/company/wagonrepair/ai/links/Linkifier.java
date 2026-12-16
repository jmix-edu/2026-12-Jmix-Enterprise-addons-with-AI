package com.company.wagonrepair.ai.links;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Превращает номера записей в тексте ответа (ПР-0005, Р-00104) в ссылки Markdown на карточки.
 * Ссылку получают только номера из словаря: словарь собирается под правами текущего
 * пользователя, поэтому номер чужой или выдуманной записи остаётся текстом.
 */
public final class Linkifier {

    public static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}\\d])((?:ПР|Р)-\\d{4,6})(?!\\d)");

    private Linkifier() {
    }

    public static String linkify(String text, Map<String, String> urlsByNumber) {
        if (text.isEmpty() || urlsByNumber.isEmpty()) {
            return text;
        }
        Matcher matcher = NUMBER.matcher(text);
        StringBuilder result = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            String number = matcher.group(1);
            String url = urlsByNumber.get(number);
            if (url == null || insideLinkText(text, matcher.start(), matcher.end())) {
                continue;
            }
            result.append(text, last, matcher.start())
                    .append('[').append(number).append("](").append(url).append(')');
            last = matcher.end();
        }
        return result.append(text, last, text.length()).toString();
    }

    /** Номер уже стоит в тексте ссылки: «[... ПР-0005 ...](url)». */
    static boolean insideLinkText(String text, int start, int end) {
        int open = text.lastIndexOf('[', start);
        if (open < 0 || text.lastIndexOf(']', start) > open) {
            return false;
        }
        int close = text.indexOf(']', end);
        int lineEnd = text.indexOf('\n', end);
        return close >= 0 && (lineEnd < 0 || close < lineEnd)
                && close + 1 < text.length() && text.charAt(close + 1) == '(';
    }
}
