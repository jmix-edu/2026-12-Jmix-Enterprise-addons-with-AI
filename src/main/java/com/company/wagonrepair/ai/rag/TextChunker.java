package com.company.wagonrepair.ai.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * Режет статью в Markdown на фрагменты для поиска: абзацы склеиваются до лимита длины,
 * каждый фрагмент начинается с заголовка своего раздела - без него фрагмент «пять
 * рабочих дней» не найти по вопросу о согласовании.
 */
public final class TextChunker {

    private TextChunker() {
    }

    public static List<String> chunk(String markdown, int maxChars) {
        List<String> chunks = new ArrayList<>();
        String heading = "";
        StringBuilder current = new StringBuilder();
        for (String block : markdown.split("\\n\\s*\\n")) {
            String paragraph = block.strip();
            if (paragraph.isEmpty()) {
                continue;
            }
            if (paragraph.startsWith("#")) {
                flush(chunks, current);
                String[] lines = paragraph.split("\\n", 2);
                heading = lines[0].replaceFirst("^#+\\s*", "").strip();
                if (lines.length < 2 || lines[1].isBlank()) {
                    continue;
                }
                paragraph = lines[1].strip();
            }
            for (String piece : split(paragraph, maxChars - heading.length() - 2)) {
                if (!current.isEmpty() && current.length() + piece.length() + 2 > maxChars) {
                    flush(chunks, current);
                }
                if (current.isEmpty() && !heading.isEmpty()) {
                    current.append(heading).append("\n\n");
                }
                if (!current.isEmpty() && !current.toString().endsWith("\n\n")) {
                    current.append("\n\n");
                }
                current.append(piece);
            }
        }
        flush(chunks, current);
        return chunks;
    }

    private static void flush(List<String> chunks, StringBuilder current) {
        if (!current.isEmpty()) {
            chunks.add(current.toString().strip());
            current.setLength(0);
        }
    }

    /** Абзац длиннее лимита делится по предложениям, предложение длиннее лимита - жёстко. */
    private static List<String> split(String paragraph, int limit) {
        int max = Math.max(limit, 20);
        if (paragraph.length() <= max) {
            return List.of(paragraph);
        }
        List<String> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (String sentence : paragraph.split("(?<=[.!?])\\s+")) {
            while (sentence.length() > max) {
                if (!part.isEmpty()) {
                    parts.add(part.toString());
                    part.setLength(0);
                }
                parts.add(sentence.substring(0, max));
                sentence = sentence.substring(max);
            }
            if (!part.isEmpty() && part.length() + sentence.length() + 1 > max) {
                parts.add(part.toString());
                part.setLength(0);
            }
            if (!part.isEmpty()) {
                part.append(' ');
            }
            part.append(sentence);
        }
        if (!part.isEmpty()) {
            parts.add(part.toString());
        }
        return parts;
    }
}
