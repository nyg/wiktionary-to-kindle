package edu.self.w2k.render;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import edu.self.w2k.model.WiktionaryEntry;

final class Etymology {

    private static final String TREE_HEADING = "Etymology tree";
    private static final int LONGEST_TREE_LINE = 60;
    private static final String BULLET = "• ";

    private static final Pattern MAGIC_WORD = Pattern.compile("__[A-Z]+__");
    private static final Pattern LANGUAGE_MARKER = Pattern.compile("\\s*\\^\\([^)]*\\)");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern LIST_MARKER = Pattern.compile("^[*#:]+\\s*");
    private static final Pattern NOT_IN_HEADWORD = Pattern.compile("[\\p{M}\\p{Cf}*]");

    private Etymology() {}

    static void appendTo(StringBuilder sb, WiktionaryEntry entry) {
        List<String> lines = linesOf(entry);
        if (!lines.isEmpty()) {
            sb.append("<div>[")
                    .append(lines.stream().map(HtmlText::escape).collect(Collectors.joining("<br/>")))
                    .append("]</div>");
        }
    }

    static List<String> linesOf(WiktionaryEntry entry) {
        Stream<String> raw = HtmlText.isBlank(entry.etymologyText())
                ? entry.etymologyTexts().stream().filter(Objects::nonNull).flatMap(String::lines)
                : withoutTrees(entry);
        return raw.map(Etymology::cleaned).filter(line -> !line.isEmpty()).toList();
    }

    private static String cleaned(String line) {
        String text = MAGIC_WORD.matcher(line).replaceAll("");
        text = LANGUAGE_MARKER.matcher(text).replaceAll("");
        text = WHITESPACE.matcher(text).replaceAll(" ").strip();
        Matcher marker = LIST_MARKER.matcher(text);
        if (!marker.find()) {
            return text;
        }
        String item = text.substring(marker.end());
        return item.isEmpty() ? "" : BULLET + item;
    }

    // The English edition prints an ancestry tree, one node per line, ahead of the prose. Its last
    // node is the word itself. Neither a period nor the length tells a node from prose: nodes carry
    // abbreviations ("Proto-Indo-European *gʷerh₃-der."), and prose can be a short unpunctuated line.
    private static Stream<String> withoutTrees(WiktionaryEntry entry) {
        List<String> lines = entry.etymologyText().lines().toList();
        String lastNode = bare(entry.lang() + " " + entry.word());
        List<String> prose = new ArrayList<>();
        int next = 0;
        while (next < lines.size()) {
            String line = lines.get(next++);
            if (line.equals(TREE_HEADING)) {
                next += treeLength(lines.subList(next, lines.size()), lastNode);
            }
            else {
                prose.add(line);
            }
        }
        return prose.stream();
    }

    private static int treeLength(List<String> lines, String lastNode) {
        int nextTree = lines.indexOf(TREE_HEADING);
        List<String> section = nextTree < 0 ? lines : lines.subList(0, nextTree);
        int last = section.stream().map(Etymology::bare).toList().lastIndexOf(lastNode);
        return last >= 0 ? last + 1 : (int) section.stream().takeWhile(Etymology::looksLikeNode).count();
    }

    private static boolean looksLikeNode(String line) {
        return line.length() < LONGEST_TREE_LINE && !line.endsWith(".");
    }

    // A node spells the word with the macrons, accents and reconstruction asterisk its headword lacks.
    private static String bare(String text) {
        return NOT_IN_HEADWORD.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
    }
}
