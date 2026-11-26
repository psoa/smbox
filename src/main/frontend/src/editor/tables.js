// Tables (design §2.4, §2.7.6, §2.7.7): every table has exactly one header row, cells hold
// paragraphs without hard breaks, and deleting the last row deletes the table.
import { Extension, findParentNode } from '@tiptap/core';
import { Plugin, PluginKey } from '@tiptap/pm/state';
import { Table, TableCell, TableHeader, TableRow } from '@tiptap/extension-table';

const CELL_TYPES = new Set(['tableCell', 'tableHeader']);

function findTable(state) {
    return findParentNode((node) => node.type.name === 'table')(state.selection);
}

export function isInTable(state) {
    return findTable(state) != null;
}

// Keeps the first row as header cells and every other row as body cells, whatever produced the
// table (deleting the header row, paste, a header toggle).
const headerRowKey = new PluginKey('smboxHeaderRow');

function headerRowPlugin() {
    return new Plugin({
        key: headerRowKey,
        appendTransaction(transactions, oldState, newState) {
            if (!transactions.some((tr) => tr.docChanged)) {
                return null;
            }
            const { tableHeader, tableCell } = newState.schema.nodes;
            const tr = newState.tr;
            newState.doc.descendants((node, pos) => {
                if (node.type.name !== 'table') {
                    return true;
                }
                // Changing a cell's type keeps its size, so positions stay valid while iterating.
                node.forEach((row, offset, rowIndex) => {
                    let cellPos = pos + 1 + offset + 1;
                    row.forEach((cell) => {
                        const wanted = rowIndex === 0 ? tableHeader : tableCell;
                        if (cell.type !== wanted) {
                            tr.setNodeMarkup(cellPos, wanted, cell.attrs, cell.marks);
                        }
                        cellPos += cell.nodeSize;
                    });
                });
                return false;
            });
            return tr.docChanged ? tr : null;
        },
    });
}

// §2.7.6: a hard break in a cell would be saved as <br>, which the server shows literally.
const noHardBreakKey = new PluginKey('smboxNoHardBreakInCells');

function noHardBreakInCellsPlugin() {
    return new Plugin({
        key: noHardBreakKey,
        appendTransaction(transactions, oldState, newState) {
            if (!transactions.some((tr) => tr.docChanged)) {
                return null;
            }
            const breaks = [];
            newState.doc.descendants((node, pos) => {
                if (node.type.name === 'hardBreak') {
                    const $pos = newState.doc.resolve(pos);
                    for (let depth = $pos.depth; depth > 0; depth--) {
                        if (CELL_TYPES.has($pos.node(depth).type.name)) {
                            breaks.push(pos);
                            break;
                        }
                    }
                }
                return true;
            });
            if (breaks.length === 0) {
                return null;
            }
            const tr = newState.tr;
            for (const pos of breaks.reverse()) {
                tr.replaceWith(pos, pos + 1, newState.schema.text(' '));
            }
            return tr;
        },
    });
}

const HeaderRowTable = Table.extend({
    addCommands() {
        const commands = this.parent?.() ?? {};
        return {
            ...commands,
            // There is always a header row; withHeaderRow is ignored.
            insertTable: (options = {}) => commands.insertTable({ ...options, withHeaderRow: true }),
            // §2.7.7: deleting the only row left deletes the table. Deleting the header row
            // otherwise works as usual and the plugin above promotes the next row.
            deleteRow: () => (props) => {
                const table = findTable(props.state);
                if (table && table.node.childCount <= 1) {
                    return props.commands.deleteTable();
                }
                return commands.deleteRow()(props);
            },
        };
    },
    addProseMirrorPlugins() {
        return [...(this.parent?.() ?? []), headerRowPlugin(), noHardBreakInCellsPlugin()];
    },
});

// Shift+Enter / Mod+Enter inside a cell does nothing instead of inserting a hard break.
const NoHardBreakKeys = Extension.create({
    name: 'smboxNoHardBreakKeys',
    priority: 1000,
    addKeyboardShortcuts() {
        const swallowInTable = () => isInTable(this.editor.state);
        return { 'Shift-Enter': swallowInTable, 'Mod-Enter': swallowInTable };
    },
});

export function tableExtensions() {
    return [
        HeaderRowTable.configure({ resizable: false }),
        TableRow,
        // Paragraph-only cells (§2.4).
        TableCell.extend({ content: 'paragraph' }),
        TableHeader.extend({ content: 'paragraph' }),
        NoHardBreakKeys,
    ];
}
