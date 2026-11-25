// Entry point of editor.bundle.js (global SmboxEditor). Step 8 only builds the editor;
// step 9 adds the toolbar and wires it into the post form.
import { Editor } from '@tiptap/core';
import { buildExtensions, isAllowedUrl, transformPastedHTML } from './extensions.js';

export { isAllowedUrl, transformPastedHTML };

/**
 * Creates a TipTap editor on `element`, loaded with `markdown`.
 * Read the result with `editor.getMarkdown()`.
 */
export function createEditor(element, { markdown = '', placeholder = '', editable = true, onUpdate } = {}) {
    const options = {
        element,
        editable,
        extensions: buildExtensions({ placeholder }),
        editorProps: { transformPastedHTML },
    };
    // Only set when given: an undefined handler replaces TipTap's default and breaks emit().
    if (onUpdate) {
        options.onUpdate = ({ editor: current }) => onUpdate(current);
    }
    const editor = new Editor(options);
    editor.commands.setContent(markdown, { contentType: 'markdown', emitUpdate: false });
    return editor;
}
