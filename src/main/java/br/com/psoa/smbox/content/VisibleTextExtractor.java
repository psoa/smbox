package br.com.psoa.smbox.content;

import java.text.Normalizer;

import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.CustomNode;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;

/**
 * The words a reader sees in a parsed post, for the list preview and search. Works on the
 * AST, never on HTML: link text (not the URL), image alt text, code and raw-HTML literals are
 * kept; highlight adds no separator; block ends add {@code \n}, table cells a space, soft
 * breaks a space and hard breaks {@code \n}. The result is NFC-normalised.
 */
public final class VisibleTextExtractor {

    private VisibleTextExtractor() {}

    public static String extract(Node document) {
        StringBuilder out = new StringBuilder();
        document.accept(new TextVisitor(out));
        return Normalizer.normalize(out, Normalizer.Form.NFC);
    }

    /** True when there is no visible character (U+00A0 counts as blank). */
    public static boolean isBlank(Node document) {
        return extract(document).replace(' ', ' ').isBlank();
    }

    private static final class TextVisitor extends AbstractVisitor {

        private final StringBuilder out;

        TextVisitor(StringBuilder out) {
            this.out = out;
        }

        @Override
        public void visit(Text text) {
            out.append(text.getLiteral());
        }

        @Override
        public void visit(Code code) {
            out.append(code.getLiteral());
        }

        @Override
        public void visit(HtmlInline htmlInline) {
            out.append(htmlInline.getLiteral());
        }

        @Override
        public void visit(SoftLineBreak softLineBreak) {
            out.append(' ');
        }

        @Override
        public void visit(HardLineBreak hardLineBreak) {
            out.append('\n');
        }

        @Override
        public void visit(Image image) {
            out.append(MarkdownService.altText(image));
        }

        @Override
        public void visit(Paragraph paragraph) {
            visitChildren(paragraph);
            out.append('\n');
        }

        @Override
        public void visit(Heading heading) {
            visitChildren(heading);
            out.append('\n');
        }

        @Override
        public void visit(FencedCodeBlock codeBlock) {
            appendBlockLiteral(codeBlock.getLiteral());
        }

        @Override
        public void visit(IndentedCodeBlock codeBlock) {
            appendBlockLiteral(codeBlock.getLiteral());
        }

        @Override
        public void visit(HtmlBlock htmlBlock) {
            appendBlockLiteral(htmlBlock.getLiteral());
        }

        @Override
        public void visit(ThematicBreak thematicBreak) {
            out.append('\n');
        }

        // Task markers, highlights and strikethrough add nothing of their own;
        // table cells are space-separated and each row ends a line.
        @Override
        public void visit(CustomNode customNode) {
            if (customNode instanceof TableCell && customNode.getPrevious() != null) {
                out.append(' ');
            }
            visitChildren(customNode);
            if (customNode instanceof TableRow) {
                out.append('\n');
            }
        }

        private void appendBlockLiteral(String literal) {
            out.append(literal.endsWith("\n") ? literal.substring(0, literal.length() - 1) : literal);
            out.append('\n');
        }
    }
}
