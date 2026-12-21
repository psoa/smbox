// Mounts the rich text editor (editor.bundle.js, global SmboxEditor) on the add/edit post form.
// The real <textarea name="content"> stays in the form: it is hidden once the editor has started
// and filled with the editor's Markdown on submit. If anything fails before that, the textarea
// stays visible and usable. All user-visible strings come from the template (th:text, data-*).
// No alert/confirm/prompt: they are not wired up in the WebView.
//
// It also registers window.smboxDirty() for lang-guard.js: true when the title or the content
// differs from what the page opened with. lang-guard.js itself compares the other fields (date and
// categories). Checked only when asked (on a click that would leave the page), never per keystroke.
(() => {
    'use strict';

    const textarea = document.getElementById('content');
    if (!textarea) {
        return;
    }
    const form = textarea.form;
    const title = document.getElementById('subject');
    const titleBaseline = title ? title.value : '';
    // A page re-rendered after a validation error holds input that was never saved.
    const unsavedOnLoad = form !== null && form.querySelector('[data-field-error]') !== null;
    let submitted = false;

    function trackChanges(contentChanged) {
        window.smboxDirty = () => !submitted
            && (unsavedOnLoad || (title !== null && title.value !== titleBaseline) || contentChanged());
    }

    // Plain textarea until (and unless) the editor starts.
    const textareaBaseline = textarea.value;
    trackChanges(() => textarea.value !== textareaBaseline);

    function trackSubmit(blockSubmit) {
        if (form) {
            form.addEventListener('submit', (event) => {
                if (blockSubmit && blockSubmit(event)) {
                    event.preventDefault();
                    return;
                }
                submitted = true;
            });
        }
    }

    const container = document.querySelector('[data-editor]');
    if (!container || !window.SmboxEditor) {
        trackSubmit(null);
        return;
    }
    const toolbar = container.querySelector('.editor-toolbar');
    const tableControls = container.querySelector('[data-table-controls]');
    const popover = container.querySelector('[data-link-popover]');
    const linkInput = container.querySelector('[data-link-input]');
    const linkError = container.querySelector('[data-link-error]');
    const emptyError = container.querySelector('[data-empty-error]');

    let editor;
    try {
        editor = window.SmboxEditor.createEditor(container.querySelector('[data-editor-surface]'), {
            markdown: textarea.value,
            placeholder: container.dataset.placeholder || '',
            ariaLabel: container.dataset.label || '',
            className: 'md-content',
        });
    } catch (error) {
        console.error('Smbox editor failed to start; using the plain textarea', error);
        trackSubmit(null);
        return;
    }

    // The serializer normalises the loaded Markdown, so the baseline is the editor's own output
    // right after loading: an untouched (e.g. converted legacy) post is not dirty.
    const contentBaseline = editor.getMarkdown();
    trackChanges(() => editor.getMarkdown() !== contentBaseline);

    container.hidden = false;
    textarea.hidden = true;
    // The textarea's display utility class would otherwise override the hidden attribute.
    textarea.style.display = 'none';
    // A hidden required field would block submit without a visible message.
    textarea.required = false;

    const COMMANDS = {
        h2: (chain) => chain.toggleHeading({ level: 2 }),
        h3: (chain) => chain.toggleHeading({ level: 3 }),
        bold: (chain) => chain.toggleBold(),
        toggleItalic: (chain) => chain.toggleItalic(),
        strike: (chain) => chain.toggleStrike(),
        highlight: (chain) => chain.toggleHighlight(),
        code: (chain) => chain.toggleCode(),
        bullet: (chain) => chain.toggleBulletList(),
        ordered: (chain) => chain.toggleOrderedList(),
        checklist: (chain) => chain.toggleTaskList(),
        quote: (chain) => chain.toggleBlockquote(),
        codeblock: (chain) => chain.toggleCodeBlock(),
        insertTable: (chain) => chain.insertTable({ rows: 2, cols: 3 }),
        clear: (chain) => chain.unsetAllMarks().clearNodes(),
        addRow: (chain) => chain.addRowAfter(),
        removeRow: (chain) => chain.deleteRow(),
        addCol: (chain) => chain.addColumnAfter(),
        removeCol: (chain) => chain.deleteColumn(),
        deleteTable: (chain) => chain.deleteTable(),
    };

    const ACTIVE = {
        h2: () => editor.isActive('heading', { level: 2 }),
        h3: () => editor.isActive('heading', { level: 3 }),
        bold: () => editor.isActive('bold'),
        toggleItalic: () => editor.isActive('italic'),
        strike: () => editor.isActive('strike'),
        highlight: () => editor.isActive('highlight'),
        code: () => editor.isActive('code'),
        link: () => editor.isActive('link'),
        bullet: () => editor.isActive('bulletList'),
        ordered: () => editor.isActive('orderedList'),
        checklist: () => editor.isActive('taskList'),
        quote: () => editor.isActive('blockquote'),
        codeblock: () => editor.isActive('codeBlock'),
        insertTable: () => editor.isActive('table'),
    };

    function refreshToolbar() {
        for (const button of toolbar.querySelectorAll('[data-cmd]')) {
            const isActive = ACTIVE[button.dataset.cmd];
            if (isActive) {
                const active = isActive();
                button.classList.toggle('is-active', active);
                button.setAttribute('aria-pressed', String(active));
            }
        }
        tableControls.hidden = !editor.isActive('table');
    }

    function showLinkError(show) {
        linkError.hidden = !show;
        linkInput.setAttribute('aria-invalid', String(show));
    }

    function openPopover() {
        linkInput.value = editor.getAttributes('link').href || '';
        showLinkError(false);
        popover.hidden = false;
        linkInput.focus();
        linkInput.select();
    }

    function closePopover() {
        popover.hidden = true;
        editor.commands.focus();
    }

    function applyLink() {
        const href = linkInput.value.trim();
        if (href === '') {
            editor.chain().focus().extendMarkRange('link').unsetLink().run();
            closePopover();
            return;
        }
        if (!window.SmboxEditor.isAllowedUrl(href)) {
            showLinkError(true);
            linkInput.focus();
            return;
        }
        editor.chain().focus().extendMarkRange('link').setLink({ href }).run();
        closePopover();
    }

    toolbar.addEventListener('click', (event) => {
        const button = event.target.closest('[data-cmd]');
        if (!button) {
            return;
        }
        event.preventDefault();
        if (button.dataset.cmd === 'link') {
            if (popover.hidden) {
                openPopover();
            } else {
                closePopover();
            }
            return;
        }
        const command = COMMANDS[button.dataset.cmd];
        if (command) {
            command(editor.chain().focus()).run();
        }
    });

    popover.addEventListener('click', (event) => {
        const button = event.target.closest('[data-link-action]');
        if (!button) {
            return;
        }
        event.preventDefault();
        const action = button.dataset.linkAction;
        if (action === 'apply') {
            applyLink();
        } else if (action === 'remove') {
            editor.chain().focus().extendMarkRange('link').unsetLink().run();
            closePopover();
        } else if (action === 'open') {
            const href = linkInput.value.trim() || editor.getAttributes('link').href || '';
            const opened = window.SmboxEditor.isAllowedUrl(href) && window.SmboxShell?.openLink(href.trim());
            showLinkError(!opened);
        }
    });

    // The WebView leaves event.key empty and sets only keyCode (13 Enter, 27 Escape).
    linkInput.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' || event.keyCode === 13) {
            event.preventDefault();
            applyLink();
        } else if (event.key === 'Escape' || event.keyCode === 27) {
            event.preventDefault();
            closePopover();
        }
    });

    function isEmpty() {
        return editor.state.doc.textContent.trim() === '';
    }

    editor.on('selectionUpdate', refreshToolbar);
    editor.on('transaction', refreshToolbar);
    editor.on('update', () => {
        if (!emptyError.hidden && !isEmpty()) {
            emptyError.hidden = true;
        }
    });
    refreshToolbar();

    trackSubmit(() => {
        if (isEmpty()) {
            emptyError.hidden = false;
            editor.commands.focus();
            return true;
        }
        textarea.value = editor.getMarkdown();
        return false;
    });
})();
