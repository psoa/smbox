// In-page modal dialogs (templates/fragments/dialog.html). The WebView has no handlers for
// alert/confirm/prompt, so they must never be used; ask here instead.
//
// SmboxDialog.open(id) shows the dialog and resolves true for the confirm button, false for
// cancel, Escape or a click on the backdrop. Focus moves to the cancel button (the safe choice),
// Tab stays inside the dialog, and focus returns to where it was when the dialog closes.
// Links with data-confirm-dialog="<dialog id>" ask first and follow the link only on confirm.
(function () {
    'use strict';

    const FOCUSABLE = 'button:not([disabled]), [href], input:not([disabled]), select, textarea, [tabindex]:not([tabindex="-1"])';

    function createDialog(root) {
        const doc = root.ownerDocument;
        let pending = null;

        function focusable() {
            return Array.from(root.querySelectorAll(FOCUSABLE)).filter((element) => !element.closest('[hidden]'));
        }

        function close(result) {
            if (!pending) {
                return;
            }
            const { resolve, previous } = pending;
            pending = null;
            root.hidden = true;
            doc.removeEventListener('keydown', onKeydown, true);
            root.removeEventListener('click', onClick);
            if (previous && typeof previous.focus === 'function') {
                previous.focus();
            }
            resolve(result);
        }

        // The WebView leaves event.key empty and sets only keyCode (27 Escape, 9 Tab).
        function onKeydown(event) {
            if (event.key === 'Escape' || event.keyCode === 27) {
                event.preventDefault();
                close(false);
            } else if (event.key === 'Tab' || event.keyCode === 9) {
                const elements = focusable();
                if (elements.length === 0) {
                    event.preventDefault();
                    return;
                }
                const first = elements[0];
                const last = elements[elements.length - 1];
                const active = doc.activeElement;
                if (event.shiftKey && (active === first || !root.contains(active))) {
                    event.preventDefault();
                    last.focus();
                } else if (!event.shiftKey && (active === last || !root.contains(active))) {
                    event.preventDefault();
                    first.focus();
                }
            }
        }

        function onClick(event) {
            if (event.target.closest('[data-dialog-confirm]')) {
                close(true);
            } else if (event.target.closest('[data-dialog-cancel]')) {
                close(false);
            }
        }

        return {
            open() {
                if (pending) {
                    return pending.promise;
                }
                let resolve;
                const promise = new Promise((done) => {
                    resolve = done;
                });
                pending = { resolve, promise, previous: doc.activeElement };
                root.hidden = false;
                doc.addEventListener('keydown', onKeydown, true);
                root.addEventListener('click', onClick);
                const cancel = root.querySelector('[data-dialog-cancel]:not(.dialog-backdrop)');
                (cancel || root.querySelector('[role="dialog"]')).focus();
                return promise;
            },
            isOpen() {
                return pending !== null;
            },
        };
    }

    function attachConfirmLinks(doc, { dialogs, navigate }) {
        doc.addEventListener('click', (event) => {
            const link = event.target instanceof doc.defaultView.Element ? event.target.closest('a[data-confirm-dialog]') : null;
            if (!link || event.defaultPrevented || event.button !== 0) {
                return;
            }
            const dialog = dialogs.get(link.dataset.confirmDialog);
            if (!dialog) {
                return;
            }
            event.preventDefault();
            dialog.open().then((confirmed) => {
                if (confirmed) {
                    navigate(link.href);
                }
            });
        });
    }

    function registry(doc) {
        const dialogs = new Map();
        return {
            get(id) {
                if (!dialogs.has(id)) {
                    const root = doc.getElementById(id);
                    if (!root || !root.hasAttribute('data-dialog')) {
                        return null;
                    }
                    dialogs.set(id, createDialog(root));
                }
                return dialogs.get(id);
            },
            open(id) {
                const dialog = this.get(id);
                return dialog ? dialog.open() : Promise.resolve(false);
            },
        };
    }

    const api = { createDialog, attachConfirmLinks, registry };
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = api;
        return;
    }
    const dialogs = registry(document);
    window.SmboxDialog = Object.freeze({ open: (id) => dialogs.open(id), get: (id) => dialogs.get(id) });
    attachConfirmLinks(document, { dialogs, navigate: (href) => window.location.assign(href) });
})();
