package com.wildcrown.guide;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reads a guide file. "=== id | icon | title" starts a section and "== id | icon | title" a chapter. Inside a chapter "@needs" names
 * the mod it is about, "@open" the original book, and "@animals" adds the pages of Alex's Mobs behind it. "# " is a heading, "- " a
 * point and "{key.name}" the key the player has set.
 */
public final class GuideText {
    public static final Pattern KEY = Pattern.compile("\\{(key\\.[A-Za-z0-9_.]+)}");

    public record Section(String id, String icon, String title, List<Chapter> chapters) {}

    public record Chapter(String id, String icon, String title, String needs, String opens, boolean animals, List<String> lines) {}

    private GuideText() {}

    public static List<Section> parse(List<String> file) {
        List<Section> sections = new ArrayList<>();
        String[] head = null;
        String needs = "";
        String opens = "";
        boolean animals = false;
        List<String> lines = new ArrayList<>();
        for (int i = 0; i <= file.size(); i++) {
            String line = i == file.size() ? "== " : file.get(i).strip();
            if (line.startsWith("==")) {
                if (head != null) {
                    sections.get(sections.size() - 1).chapters().add(new Chapter(head[0], head[1], head[2], needs, opens, animals, trim(lines)));
                }
                head = null;
                needs = "";
                opens = "";
                animals = false;
                lines = new ArrayList<>();
                if (line.startsWith("=== ")) {
                    String[] parts = split(line.substring(4));
                    sections.add(new Section(parts[0], parts[1], parts[2], new ArrayList<>()));
                } else if (i < file.size()) {
                    head = split(line.substring(3));
                }
            } else if (line.startsWith("@needs ")) {
                needs = line.substring(7);
            } else if (line.startsWith("@open ")) {
                opens = line.substring(6);
            } else if (line.equals("@animals")) {
                animals = true;
            } else {
                lines.add(line);
            }
        }
        return sections;
    }

    /** A page of the animal dictionary: lines are broken anywhere, only {@code <NEWLINE>} ends a paragraph. */
    public static List<String> animalPage(String text) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.replace("\uFEFF", "").replace("\r", "").split("<NEWLINE>")) {
            String joined = paragraph.replace('\n', ' ').replaceAll("<[A-Z]+>", "").replaceAll(" +", " ").strip();
            if (!joined.isEmpty()) {
                lines.add(joined);
                lines.add("");
            }
        }
        return trim(lines);
    }

    private static String[] split(String heading) {
        String[] parts = heading.split("\\|");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Not \"id | icon | title\": " + heading);
        }
        return new String[] {parts[0].strip(), parts[1].strip(), parts[2].strip()};
    }

    private static List<String> trim(List<String> lines) {
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return lines;
    }
}
