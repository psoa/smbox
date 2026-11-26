module.exports = {
    content: ['./src/main/resources/templates/**/*.html'],
    // Message keys such as #{editor.toolbar.italic} and #{editor.table.addRow} contain bare
    // utility names; no template uses these utilities, so don't generate them.
    blocklist: ['italic', 'table'],
    theme: {
        extend: {
            fontFamily: {
                sans: ['Inter', 'ui-sans-serif', 'system-ui'],
                serif: ['Merriweather', 'ui-serif', 'Georgia'],
            },
        },
    },
    plugins: [],
};
