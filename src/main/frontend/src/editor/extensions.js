// TipTap extension set from docs/design/rich-text-editor.md §2.4, shared by the browser bundle
// and the Node tests so both exercise exactly the same schema.
import StarterKit from '@tiptap/starter-kit';
import { Markdown } from '@tiptap/markdown';
import Highlight from '@tiptap/extension-highlight';
import Link from '@tiptap/extension-link';
import { Table, TableCell, TableHeader, TableRow } from '@tiptap/extension-table';
import { TaskList, TaskItem } from '@tiptap/extension-list';
import { Placeholder } from '@tiptap/extensions';

const ALLOWED_URL = /^(https?:\/\/[^\s/]|mailto:\S)/i;

/** Only absolute http(s) URLs with a host and non-empty mailto links (same rule as the server). */
export function isAllowedUrl(url) {
    return typeof url === 'string' && ALLOWED_URL.test(url.trim());
}

// Every table has exactly one header row (GFM tables always do), so insertTable ignores
// withHeaderRow and always creates one. There is no header toggle.
const HeaderRowTable = Table.extend({
    addCommands() {
        const commands = this.parent?.() ?? {};
        return {
            ...commands,
            insertTable: (options = {}) => commands.insertTable({ ...options, withHeaderRow: true }),
        };
    },
});

export function buildExtensions({ placeholder = '' } = {}) {
    return [
        StarterKit.configure({
            heading: { levels: [2, 3] },
            // Not in §2.4: underline has no Markdown form; link is configured below.
            underline: false,
            link: false,
        }),
        Highlight.configure({ multicolor: false }),
        Link.configure({
            openOnClick: false,
            autolink: false,
            linkOnPaste: true,
            protocols: ['mailto'],
            defaultProtocol: 'https',
            isAllowedUri: (url) => isAllowedUrl(url),
            HTMLAttributes: { rel: 'noopener noreferrer', target: null },
        }),
        TaskList,
        TaskItem.configure({ nested: true }),
        HeaderRowTable.configure({ resizable: false }),
        TableRow,
        // Paragraph-only cells (§2.4).
        TableCell.extend({ content: 'paragraph' }),
        TableHeader.extend({ content: 'paragraph' }),
        Placeholder.configure({ placeholder }),
        Markdown.configure({ markedOptions: { gfm: true } }),
    ];
}

/** Paste filter from §2.4: drop img/script/style before the schema sees the HTML. */
export function transformPastedHTML(html) {
    return html
        .replace(/<(script|style)\b[\s\S]*?<\/\1\s*>/gi, '')
        .replace(/<img\b[^>]*>/gi, '');
}
