// Smbox desktop shell: links that leave the app open in the system browser (or mail program)
// through POST /desktop/open-link, so the app window never navigates away. Same-origin links
// behave as usual. Inside the editor (.ProseMirror) this script handles only Ctrl/Meta+click. A plain
// click opens the link too, on purpose: the WebView starts to follow it, and the navigation guard in
// SmboxApplication cancels that load and opens the link externally.
// No dialogs (alert/confirm/prompt are not wired up in the WebView).
(() => {
    'use strict';

    const ALLOWED_PROTOCOLS = new Set(['http:', 'https:', 'mailto:']);

    function openExternally(url) {
        fetch('/desktop/open-link', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'X-Smbox': '1' },
            body: JSON.stringify({ url: url.href })
        }).catch(() => {});
    }

    function isAllowed(url) {
        if (!ALLOWED_PROTOCOLS.has(url.protocol)) {
            return false;
        }
        return url.protocol === 'mailto:' ? url.pathname.length > 0 : url.hostname.length > 0;
    }

    document.addEventListener('click', (event) => {
        if (event.defaultPrevented || event.button !== 0) {
            return;
        }
        const link = event.target instanceof Element ? event.target.closest('a[href]') : null;
        if (!link) {
            return;
        }
        const inEditor = link.closest('.ProseMirror') !== null;
        if (inEditor && !(event.ctrlKey || event.metaKey)) {
            return;
        }

        let url;
        try {
            url = new URL(link.getAttribute('href'), document.baseURI);
        } catch (e) {
            event.preventDefault();
            return;
        }
        if (url.origin === window.location.origin) {
            return;
        }

        event.preventDefault();
        if (isAllowed(url)) {
            openExternally(url);
        }
    });

    // Used by the editor's link popover ("Open"). Returns false if the URL is not allowed.
    window.SmboxShell = Object.freeze({
        openLink(href) {
            let url;
            try {
                url = new URL(href);
            } catch (e) {
                return false;
            }
            if (!isAllowed(url)) {
                return false;
            }
            openExternally(url);
            return true;
        }
    });
})();
