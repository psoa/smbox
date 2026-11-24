package br.com.psoa.smbox.content;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts a legacy plain-text post to Markdown that displays the same text, for the editor:
 * <ol>
 *   <li>CRLF/CR → LF; trailing whitespace stripped from every line.</li>
 *   <li>Markdown-significant ASCII punctuation is backslash-escaped.</li>
 *   <li>Leading spaces/tabs become literal U+00A0 (a tab = 4). Never the {@code &nbsp;} entity:
 *       the editor does not decode it inside text.</li>
 *   <li>Consecutive lines are joined with hard breaks ({@code \} + LF); a blank line separates
 *       paragraphs.</li>
 *   <li>Each further blank line is an empty paragraph in the editor's encoding: the first as
 *       extra blank lines, the rest as {@code &nbsp;} paragraphs.</li>
 * </ol>
 */
public final class PlainTextToMarkdown {

    // Escaping ':' and '.' also stops the editor's GFM autolinking of bare URLs and e-mails.
    private static final String ESCAPED = "\\`*_{}[]<>()#+-.!|~=&:";
    private static final char NBSP = ' ';

    private PlainTextToMarkdown() {}

    public static String convert(String plain) {
        if (plain == null) {
            return "";
        }
        String[] lines = plain.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);

        // Group the lines into paragraphs, counting the blank lines in front of each one.
        List<String> paragraphs = new ArrayList<>();
        List<Integer> blankLinesBefore = new ArrayList<>();
        StringBuilder current = null;
        int blanks = 0;
        for (String rawLine : lines) {
            String line = rawLine.stripTrailing();
            if (line.isEmpty()) {
                if (current != null) {
                    paragraphs.add(current.toString());
                    current = null;
                }
                blanks++;
                continue;
            }
            if (current == null) {
                blankLinesBefore.add(paragraphs.isEmpty() ? 0 : blanks);
                current = new StringBuilder();
            } else {
                current.append("\\\n");
            }
            current.append(convertLine(line));
            blanks = 0;
        }
        if (current != null) {
            paragraphs.add(current.toString());
        }

        List<String> blocks = new ArrayList<>();
        for (int i = 0; i < paragraphs.size(); i++) {
            int emptyParagraphs = blankLinesBefore.get(i) - 1;
            if (emptyParagraphs >= 1) {
                blocks.add("");
            }
            for (int e = 1; e < emptyParagraphs; e++) {
                blocks.add("&nbsp;");
            }
            blocks.add(paragraphs.get(i));
        }
        return String.join("\n\n", blocks);
    }

    private static String convertLine(String line) {
        StringBuilder out = new StringBuilder(line.length() + 8);
        int i = 0;
        for (; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') {
                out.append(NBSP);
            } else if (c == '\t') {
                out.append(String.valueOf(NBSP).repeat(4));
            } else {
                break;
            }
        }
        for (; i < line.length(); i++) {
            char c = line.charAt(i);
            if (ESCAPED.indexOf(c) >= 0) {
                out.append('\\');
            }
            out.append(c);
        }
        return out.toString();
    }
}
