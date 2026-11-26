package br.com.psoa.smbox;

/**
 * Legacy (PLAIN / null-format) post used for the byte-identical read-side snapshots in
 * {@code src/test/resources/snapshots/}, captured with MockMvc before the Markdown read side
 * existed. The post id in links is replaced by {@code {id}} so the snapshots don't depend on
 * insertion order.
 */
final class LegacySnapshots {

    /** Markup-looking plain text: tags, stars, heading/list markers, blank lines, indentation. */
    static final String CONTENT = "Line one with <b>bold tag</b> and **stars** & \"quotes\" 'apos'\n"
        + "# not a heading\n"
        + "- not a list\n"
        + "1. not ordered ==not highlighted== [not](a link)\n"
        + "\n\n\n"
        + "    four leading spaces\n"
        + "\ttabbed line <script>alert(1)</script>\n"
        + "  two leading spaces and a long tail so the list preview is cut at two hundred characters: "
        + "lorem ipsum dolor sit amet, consectetur adipiscing elit.\n";

    private LegacySnapshots() {}

    static String subject(String name) {
        return "Legacy snapshot " + name;
    }

    /** The show page's content block: the {@code prose-content} div. */
    static String showBlock(String html, Long id) {
        int start = html.indexOf("<div class=\"prose-content");
        int end = html.indexOf("</div>", start) + "</div>".length();
        if (start < 0) {
            throw new IllegalStateException("No prose-content block in:\n" + html);
        }
        return withIdPlaceholder(html.substring(start, end), id);
    }

    /** The list page's {@code <article>} for the post with this subject. */
    static String listItem(String html, String subject, Long id) {
        int at = html.indexOf(">" + subject + "<");
        if (at < 0) {
            throw new IllegalStateException("No list item for " + subject + " in:\n" + html);
        }
        int start = html.lastIndexOf("<article", at);
        int end = html.indexOf("</article>", at) + "</article>".length();
        return withIdPlaceholder(html.substring(start, end), id);
    }

    private static String withIdPlaceholder(String block, Long id) {
        return block.replace("/" + id + "\"", "/{id}\"");
    }
}
