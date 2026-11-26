package br.com.psoa.smbox.content;

import java.util.Map;
import java.util.Set;

import org.commonmark.Extension;
import org.commonmark.node.CustomNode;
import org.commonmark.node.Node;
import org.commonmark.node.Nodes;
import org.commonmark.node.SourceSpans;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.parser.delimiter.DelimiterProcessor;
import org.commonmark.parser.delimiter.DelimiterRun;
import org.commonmark.renderer.NodeRenderer;
import org.commonmark.renderer.html.HtmlNodeRendererContext;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * {@code ==text==} → {@link Highlight} → {@code <mark>}. Only runs of exactly two {@code =}
 * open or close a highlight; {@code ===x===} and {@code \=\=x\=\=} stay literal.
 */
public final class HighlightExtension implements Parser.ParserExtension, HtmlRenderer.HtmlRendererExtension {

    private HighlightExtension() {}

    public static Extension create() {
        return new HighlightExtension();
    }

    @Override
    public void extend(Parser.Builder parserBuilder) {
        parserBuilder.customDelimiterProcessor(new HighlightDelimiterProcessor());
    }

    @Override
    public void extend(HtmlRenderer.Builder rendererBuilder) {
        rendererBuilder.nodeRendererFactory(HighlightHtmlRenderer::new);
    }

    public static class Highlight extends CustomNode {
    }

    private static final class HighlightDelimiterProcessor implements DelimiterProcessor {

        @Override
        public char getOpeningCharacter() {
            return '=';
        }

        @Override
        public char getClosingCharacter() {
            return '=';
        }

        @Override
        public int getMinLength() {
            return 2;
        }

        @Override
        public int process(DelimiterRun openingRun, DelimiterRun closingRun) {
            if (openingRun.length() != 2 || closingRun.length() != 2) {
                return 0;
            }
            Text opener = openingRun.getOpener();
            Highlight highlight = new Highlight();

            SourceSpans spans = new SourceSpans();
            spans.addAllFrom(openingRun.getOpeners(2));
            for (Node node : Nodes.between(opener, closingRun.getCloser())) {
                highlight.appendChild(node);
                spans.addAll(node.getSourceSpans());
            }
            spans.addAllFrom(closingRun.getClosers(2));
            highlight.setSourceSpans(spans.getSourceSpans());

            opener.insertAfter(highlight);
            return 2;
        }
    }

    private static final class HighlightHtmlRenderer implements NodeRenderer {

        private final HtmlNodeRendererContext context;

        HighlightHtmlRenderer(HtmlNodeRendererContext context) {
            this.context = context;
        }

        @Override
        public Set<Class<? extends Node>> getNodeTypes() {
            return Set.of(Highlight.class);
        }

        @Override
        public void render(Node node) {
            var html = context.getWriter();
            html.tag("mark", context.extendAttributes(node, "mark", Map.of()));
            for (Node child = node.getFirstChild(); child != null; ) {
                Node next = child.getNext();
                context.render(child);
                child = next;
            }
            html.tag("/mark");
        }
    }
}
