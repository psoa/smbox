const ALLOWED_URL = /^(https?:\/\/[^\s/]|mailto:\S)/i;

/** Only absolute http(s) URLs with a host and non-empty mailto links (same rule as the server). */
export function isAllowedUrl(url) {
    return typeof url === 'string' && ALLOWED_URL.test(url.trim());
}
