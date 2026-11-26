// TipTap extension set from docs/design/rich-text-editor.md §2.4, shared by the browser bundle
// and the Node tests so both exercise exactly the same schema.
import StarterKit from '@tiptap/starter-kit';
import Highlight from '@tiptap/extension-highlight';
import Link from '@tiptap/extension-link';
import { TaskList, TaskItem } from '@tiptap/extension-list';
import { Placeholder } from '@tiptap/extensions';
import { markdownExtension } from './markdown.js';
import { tableExtensions } from './tables.js';
import { isAllowedUrl } from './urls.js';

export { isAllowedUrl };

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
        ...tableExtensions(),
        Placeholder.configure({ placeholder }),
        markdownExtension(),
    ];
}

/** Paste filter from §2.4: drop img/script/style before the schema sees the HTML. */
export function transformPastedHTML(html) {
    return html
        .replace(/<(script|style)\b[\s\S]*?<\/\1\s*>/gi, '')
        .replace(/<img\b[^>]*>/gi, '');
}
