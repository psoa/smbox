// Markdown alignment with the server (docs/design/rich-text-editor.md §2.7). The server parses the
// saved Markdown with commonmark-java, so what the editor writes must mean the same thing there.
import { Marked } from 'marked';
import { Markdown } from '@tiptap/markdown';
import { isAllowedUrl } from './urls.js';

// §2.7.4: raw HTML is literal text, never markup. Without the html (block) and tag (inline)
// tokenizers, marked lexes "<b>x</b>" as plain text; the serializer then writes it back with
// entities (&lt;b&gt;), which the server also shows literally. Markdown between inline tags is
// still parsed, as on the server. A dedicated instance keeps marked's global defaults untouched.
function createMarked() {
    const marked = new Marked({ gfm: true });
    marked.use({
        tokenizer: {
            html() {
                return undefined;
            },
            tag() {
                return undefined;
            },
        },
    });
    return marked;
}

// §2.7.1: @tiptap/markdown escapes only \ ` * _ [ ] ~. Literal text must also survive a reload:
// "=" (highlight runs and setext underlines) and "|" (table cells) are escaped everywhere, and
// block markers are escaped where a line starts (paragraph start or after a hard break):
// "#", ">", "+", "-" and "N." / "N)". Over-escaping is harmless: "\x" is valid for any ASCII
// punctuation in CommonMark and in marked. Code (marks and blocks) is never touched.
// Leading spaces/tabs at a line start become U+00A0 (a tab = 4), as in the server's
// PlainTextToMarkdown: CommonMark would strip up to three and turn four into a code block.
const LEADING_WHITESPACE = /^[ \t]+/;
const LINE_START_MARKER = /^( *)([#>+-])/;
const LINE_START_ORDERED = /^( *\d{1,9})([.)])/;

export function indentToNbsp(whitespace) {
    return whitespace.replace(/\t/g, '    ').replace(/ /g, ' ');
}

function atLineStart(node, parentNode) {
    const siblings = parentNode?.content;
    if (!Array.isArray(siblings)) {
        return true;
    }
    const index = siblings.indexOf(node);
    return index <= 0 || siblings[index - 1]?.type === 'hardBreak';
}

function isCode(manager, node, parentNode) {
    const codeTypes = manager.codeTypes ?? new Set(['code', 'codeBlock']);
    return (parentNode?.type != null && codeTypes.has(parentNode.type))
        || (node.marks ?? []).some((mark) => codeTypes.has(typeof mark === 'string' ? mark : mark.type));
}

export function escapeText(escaped, lineStart) {
    let text = escaped.replace(/[=|]/g, '\\$&');
    if (lineStart) {
        text = text.replace(LEADING_WHITESPACE, indentToNbsp)
            .replace(LINE_START_MARKER, '$1\\$2')
            .replace(LINE_START_ORDERED, '$1\\$2');
    }
    return text;
}

// §2.7.5: a link mark whose href is not http(s)/mailto is dropped on load (its text stays).
function dropUnsafeLinks(node) {
    if (Array.isArray(node.marks)) {
        node.marks = node.marks.filter((mark) => mark.type !== 'link' || isAllowedUrl(mark.attrs?.href));
        if (node.marks.length === 0) {
            delete node.marks;
        }
    }
    (node.content ?? []).forEach(dropUnsafeLinks);
    return node;
}

function alignManager(manager) {
    const encode = manager.encodeTextForMarkdown.bind(manager);
    manager.encodeTextForMarkdown = (text, node, parentNode) => {
        const encoded = encode(text, node, parentNode);
        return isCode(manager, node, parentNode) ? encoded : escapeText(encoded, atLineStart(node, parentNode));
    };
    const parse = manager.parse.bind(manager);
    manager.parse = (markdown) => dropUnsafeLinks(parse(markdown));
}

const AlignedMarkdown = Markdown.extend({
    onBeforeCreate() {
        this.parent?.();
        if (this.editor.markdown) {
            alignManager(this.editor.markdown);
        }
    },
});

/** One marked instance per editor: the manager registers its tokenizers on it at creation. */
export function markdownExtension() {
    return AlignedMarkdown.configure({ marked: createMarked() });
}
