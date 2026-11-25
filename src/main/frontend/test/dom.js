// Installs a happy-dom window as the global DOM so TipTap/ProseMirror run under `node --test`.
import { Window } from 'happy-dom';

export const window = new Window({ url: 'http://127.0.0.1/' });

const GLOBALS = ['window', 'document', 'navigator', 'Node', 'HTMLElement', 'Element', 'DocumentFragment',
    'MutationObserver', 'getComputedStyle', 'requestAnimationFrame', 'cancelAnimationFrame', 'DOMParser',
    'Text', 'Range', 'Selection', 'KeyboardEvent', 'InputEvent', 'ClipboardEvent', 'Event'];

for (const key of GLOBALS) {
    if (window[key] === undefined) {
        continue;
    }
    const value = typeof window[key] === 'function' && /^[a-z]/.test(key) ? window[key].bind(window) : window[key];
    Object.defineProperty(globalThis, key, { value, configurable: true, writable: true });
}

export function newElement() {
    const element = document.createElement('div');
    document.body.appendChild(element);
    return element;
}
