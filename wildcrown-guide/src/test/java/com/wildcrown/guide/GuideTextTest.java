package com.wildcrown.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuideTextTest {
    private static List<GuideText.Section> read(String language) throws IOException {
        return GuideText.parse(Files.readAllLines(Path.of("src/main/resources/assets/wildcrownguide/guide/" + language + ".txt")));
    }

    @Test
    void bothLanguagesHaveTheSameChapters() throws IOException {
        compare("", 5);
        compare("peoples_", 7);
    }

    private static void compare(String book, int sections) throws IOException {
        List<GuideText.Section> russian = read(book + "ru_ru");
        List<GuideText.Section> english = read(book + "en_us");
        assertEquals(sections, russian.size());
        assertEquals(russian.size(), english.size());
        for (int i = 0; i < russian.size(); i++) {
            assertEquals(russian.get(i).id(), english.get(i).id());
            assertEquals(russian.get(i).chapters().size(), english.get(i).chapters().size());
            for (int j = 0; j < russian.get(i).chapters().size(); j++) {
                GuideText.Chapter a = russian.get(i).chapters().get(j);
                GuideText.Chapter b = english.get(i).chapters().get(j);
                assertEquals(List.of(a.id(), a.icon(), a.needs(), a.opens(), a.animals()), List.of(b.id(), b.icon(), b.needs(), b.opens(), b.animals()));
                assertEquals(shape(a), shape(b), a.id());
                assertFalse(a.lines().isEmpty(), a.id());
            }
        }
    }

    /** Headings, points and keys line by line. */
    private static List<String> shape(GuideText.Chapter chapter) {
        return chapter.lines().stream().map(line -> (line.isEmpty() ? "" : line.startsWith("# ") ? "#" : line.startsWith("- ") ? "-" : "t")
                + GuideText.KEY.matcher(line).results().map(match -> match.group(1)).sorted().toList()).toList();
    }

    @Test
    void animalPagesJoinBrokenLines() {
        assertEquals(List.of("One two.", "", "Three."), GuideText.animalPage("<NEWLINE>\r\n<NEWLINE>\r\nOne\r\ntwo.\r\n<NEWLINE>\r\nThree."));
    }
}
