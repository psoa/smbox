package br.com.psoa.smbox.content;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemMarker;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.ListBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.NodeRenderer;
import org.commonmark.renderer.html.HtmlNodeRendererContext;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Service;

/**
 * Parses post Markdown (CommonMark + GFM tables, {@code ~~strike~~}, task items and
 * {@code ==highlight==}) and renders it to sanitised HTML. Raw HTML is escaped, images
 * render as their alt text only, and the result always goes through {@link SafeHtmlPolicy}.
 *
 * <p>Blank lines follow the editor's encoding of empty paragraphs: k blank lines between
 * top-level blocks are floor((k - 1) / 2) empty paragraphs, and a paragraph holding only
 * {@code &nbsp;}/U+00A0 is another. So {@code A\n\n\n\n&nbsp;\n\nB} has two empty paragraphs.
 */
@Service
public class MarkdownService {

    private static final List<Extension> EXTENSIONS = List.of(
        TablesExtension.create(),
        StrikethroughExtension.builder().requireTwoTildes(true).build(),
        TaskListItemsExtension.create(),
        HighlightExtension.create()
    );

    private static final Pattern EMPTY_TASK = Pattern.compile("^\\[[ xX]\\]$");

    private final Parser parser = Parser.builder()
        .extensions(EXTENSIONS)
        .includeSourceSpans(IncludeSourceSpans.BLOCKS)
        .build();

    // Our renderers are registered before the extensions' so they take precedence.
    private final HtmlRenderer renderer = HtmlRenderer.builder()
        .escapeHtml(true)
        .sanitizeUrls(true)
        .nodeRendererFactory(ImageAltTextRenderer::new)
        .nodeRendererFactory(TaskMarkerRenderer::new)
        .attributeProviderFactory(context -> MarkdownService::setAttributes)
        .extensions(EXTENSIONS)
        .build();

    public Node parse(String markdown) {
        String source = markdown == null ? "" : markdown.replace("\r\n", "\n").replace('\r', '\n');
        Node document = parser.parse(source);
        emptyTaskItems(document);
        emptyNbspParagraphs(document);
        insertEmptyParagraphsForBlankRuns(document, source.split("\n", -1));
        return document;
    }

    public String render(String markdown) {
        return render(parse(markdown));
    }

    public String render(Node document) {
        return SafeHtmlPolicy.sanitize(renderer.render(document));
    }

    // The task-list extension needs text after "[ ]", but the editor writes an empty checklist
    // item as "- [ ] ". Turn those into task items with no text so they render and count as empty.
    private static void emptyTaskItems(Node document) {
        List<ListItem> items = new ArrayList<>();
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(ListItem item) {
                items.add(item);
                visitChildren(item);
            }
        });
        for (ListItem item : items) {
            if (!(item.getFirstChild() instanceof Paragraph paragraph) || taskMarker(item) != null) {
                continue;
            }
            StringBuilder text = new StringBuilder();
            for (Node child = paragraph.getFirstChild(); child != null; child = child.getNext()) {
                if (!(child instanceof Text t)) {
                    text = null;
                    break;
                }
                text.append(t.getLiteral());
            }
            if (text == null || !EMPTY_TASK.matcher(text.toString().strip()).matches()) {
                continue;
            }
            boolean checked = text.toString().strip().charAt(1) != ' ';
            while (paragraph.getFirstChild() != null) {
                paragraph.getFirstChild().unlink();
            }
            paragraph.appendChild(new TaskListItemMarker(checked));
        }
    }

    // A paragraph holding only &nbsp; / U+00A0 / whitespace is the editor's empty paragraph.
    private static void emptyNbspParagraphs(Node document) {
        List<Paragraph> blank = new ArrayList<>();
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(Paragraph paragraph) {
                if (paragraph.getFirstChild() != null && onlyBlankText(paragraph)) {
                    blank.add(paragraph);
                }
            }
        });
        for (Paragraph paragraph : blank) {
            while (paragraph.getFirstChild() != null) {
                paragraph.getFirstChild().unlink();
            }
        }
    }

    private static boolean onlyBlankText(Paragraph paragraph) {
        for (Node child = paragraph.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof Text text) {
                if (!text.getLiteral().replace(' ', ' ').isBlank()) {
                    return false;
                }
            } else if (!(child instanceof SoftLineBreak || child instanceof HardLineBreak)) {
                return false;
            }
        }
        return true;
    }

    // k blank lines before a top-level block (other than the first) stand for floor((k - 1) / 2)
    // empty paragraphs, which is how the editor (TipTap 3.35) reads them back: it writes one empty
    // paragraph as "A\n\n\n\nB" and leaves two blank lines after a table with none.
    // Leading empty paragraphs (written as leading blank lines) are not represented.
    private static void insertEmptyParagraphsForBlankRuns(Node document, String[] lines) {
        List<Node> blocks = new ArrayList<>();
        for (Node block = document.getFirstChild(); block != null; block = block.getNext()) {
            blocks.add(block);
        }
        for (int i = 1; i < blocks.size(); i++) {
            Node block = blocks.get(i);
            if (block.getSourceSpans().isEmpty()) {
                continue;
            }
            int line = block.getSourceSpans().get(0).getLineIndex() - 1;
            int blankLines = 0;
            while (line >= 0 && lines[line].isBlank()) {
                blankLines++;
                line--;
            }
            for (int empty = (blankLines - 1) / 2; empty > 0; empty--) {
                block.insertBefore(new Paragraph());
            }
        }
    }

    private static void setAttributes(Node node, String tagName, Map<String, String> attributes) {
        if (node instanceof ListItem item) {
            TaskListItemMarker marker = taskMarker(item);
            if (marker != null) {
                attributes.put("class", marker.isChecked() ? "task-item task-done" : "task-item");
            }
        } else if (node instanceof ListBlock list && hasTaskItem(list)) {
            attributes.put("class", "task-list");
        } else if (node instanceof Link) {
            attributes.put("rel", "noopener noreferrer");
        }
    }

    private static boolean hasTaskItem(ListBlock list) {
        for (Node child = list.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof ListItem item && taskMarker(item) != null) {
                return true;
            }
        }
        return false;
    }

    static TaskListItemMarker taskMarker(ListItem item) {
        Node first = item.getFirstChild();
        if (first instanceof TaskListItemMarker marker) {
            return marker;
        }
        if (first != null && first.getFirstChild() instanceof TaskListItemMarker marker) {
            return marker;
        }
        return null;
    }

    /** Text of an image's alt (its children), without any markup. */
    static String altText(Image image) {
        StringBuilder alt = new StringBuilder();
        image.accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                alt.append(text.getLiteral());
            }

            @Override
            public void visit(Code code) {
                alt.append(code.getLiteral());
            }

            @Override
            public void visit(SoftLineBreak softLineBreak) {
                alt.append(' ');
            }

            @Override
            public void visit(HardLineBreak hardLineBreak) {
                alt.append(' ');
            }
        });
        return alt.toString();
    }

    private static final class ImageAltTextRenderer implements NodeRenderer {

        private final HtmlNodeRendererContext context;

        ImageAltTextRenderer(HtmlNodeRendererContext context) {
            this.context = context;
        }

        @Override
        public Set<Class<? extends Node>> getNodeTypes() {
            return Set.of(Image.class);
        }

        @Override
        public void render(Node node) {
            context.getWriter().text(altText((Image) node));
        }
    }

    private static final class TaskMarkerRenderer implements NodeRenderer {

        private final HtmlNodeRendererContext context;

        TaskMarkerRenderer(HtmlNodeRendererContext context) {
            this.context = context;
        }

        @Override
        public Set<Class<? extends Node>> getNodeTypes() {
            return Set.of(TaskListItemMarker.class);
        }

        @Override
        public void render(Node node) {
            Map<String, String> attributes = new LinkedHashMap<>();
            attributes.put("class", "task-box");
            attributes.put("role", "checkbox");
            attributes.put("aria-checked", Boolean.toString(((TaskListItemMarker) node).isChecked()));
            attributes.put("aria-disabled", "true");
            context.getWriter().tag("span", attributes);
            context.getWriter().tag("/span");
        }
    }
}
