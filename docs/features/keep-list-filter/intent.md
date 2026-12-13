# Intent: Keep the post list filter when coming back from a post

- **Author:** the user (written by Claude Code on 2026-12-12)
- **Status:** accepted (2026-12-12) <!-- draft | in review | accepted | rejected | superseded. Only the user sets "accepted". -->

## Problem
In the user's words: "quando um filtro é adicionado, e um post é selecionado, ao clickar em voltar o
filtro se perde e não deveria. O filtro deve ser mantido."
(When a filter is applied and a post is opened, clicking "back" loses the filter. It should not: the
filter must be kept.)

Today the post list can be narrowed by a text search, by a category picked in the sidebar, or by both
together (see [search-and-filtering.md](../../requirements/search-and-filtering.md)). When the user opens
a post from that filtered list and clicks **"Back to posts"** ("Voltar para posts") at the bottom of the
post page, the app shows the full, unfiltered list. The user has to pick the category and/or type the
search again. The desktop window has no browser back button or back shortcut, so "Back to posts" is the
only way back. Switching the language (EN/PT) also drops the filter and always lands on the list.

## Proposed outcome
"Filter" below means the active search term, the active category, or both.

- **Back to posts:** when the user opens a post from a filtered list (title or "Read more") and clicks
  "Back to posts", the list comes back with the same filter: the same search term in the search box (with
  its "Found N result(s)" line and clear (x) button), the same category highlighted in the sidebar (with
  its "Filtering by category" line), or both.
- **Edit chain:** the filter travels through the whole post → edit → preview → back chain, including when
  the edit form is opened with the "Edit" button on a list card:
  - Cancel on the edit form returns to the filtered list.
  - Update saves the post and returns to the filtered list.
  - Preview shows the post, and its "Back to posts" still returns to the filtered list.
- **Post no longer matches after Update:** the filter is kept anyway. If the edit means the post no longer
  matches (e.g. its category was unticked or the search word was removed), it simply does not appear in
  the list.
- **Delete:** after confirming Delete on a post opened from a filtered list, the user lands on the
  filtered list. If nothing is left, the usual "No matches found" state with "view all posts" is shown.
- **Language switch:** switching EN/PT keeps the current page and the current filter. On the list, the
  same filtered list is shown in the new language. On a post or edit page, that same page is shown in the
  new language, and its "Back to posts", Cancel, Update, Preview and Delete still lead to the filtered
  list. The existing warning about unsaved title or content changes ("Stay" / "Switch anyway") still
  applies. This resolves the known gap "Switching language returns to the unfiltered post list" listed in
  search-and-filtering.md.
- **No filter active:** all of the above behave exactly as today (full list).
- **Choosing another view on purpose** still changes the filter as today: clicking a sidebar category, the
  "Smbox" logo, "view all posts", or the clear (x) button.

## Affected users and systems
Areas: [search-and-filtering.md](../../requirements/search-and-filtering.md),
[posts.md](../../requirements/posts.md) (View, Edit and Delete flows),
[internationalization.md](../../requirements/internationalization.md) (language switch).

Current behaviour (verified in the code, not run):
- The filters are the URL parameters `search` and `category` on the post list (`PostController.java:45-59`).
  They are only remembered while the list page itself is shown: the search form keeps the category in a
  hidden field (`list.html:21`) and the clear (x) button keeps the category (`list.html:106-110`).
- The links from a list card to a post (title and "Read more", `list.html:83` and `list.html:96`) and to
  the edit form ("Edit", `list.html:99`) carry no filter information.
- "Back to posts" on the post page always goes to the plain list (`show.html:27-29`). This is the "voltar"
  control the user means. The app adds no history or back-key handling (`static/js/smbox-shell.js`, no
  key handlers in the desktop shell), so there is no other back control.
- The EN/PT links always go to the plain list, whatever page the user is on (`layout.html:54-60`).

Flows that lose the filter today (all fixed by this feature):
1. List (filtered) → post → **Back to posts** → unfiltered list. *(The reported case.)*
2. List (filtered) → post → Edit → **Cancel** → unfiltered list (`edit.html:47`).
3. List (filtered) → post → Edit → **Update** → unfiltered list (`PostController.java:143`).
4. List (filtered) → **Edit** directly from a card → Cancel or Update → unfiltered list (same as 2 and 3).
5. List (filtered) → post → Edit → **Preview** → post → Back to posts → unfiltered list (`edit.html:51`).
6. List (filtered) → post → **Delete** (confirmed) → unfiltered list (`show.html:34`, `PostController.java:105`).
7. **Switching language** (EN/PT) from any page → unfiltered list, and the current page is left
   (`layout.html:54-60`).

Observation (not part of this feature): the posts.md baseline says Delete relies on the browser
`confirm()` and may not work in the desktop window. The code now uses an in-page dialog
(`static/js/dialog.js`, `data-confirm-dialog` on `show.html:34`), so that baseline note looks outdated.

## Constraints
- Offline, local only; works the same on Linux and Windows inside the desktop window.
- Works in English and Portuguese. Any new visible text needs both languages (this change likely needs
  none).
- No change to stored posts or categories; existing data is kept as is.
- Search and category rules stay exactly as in search-and-filtering.md (same matching, same combination
  rules, same "No matches found" state).
- Search terms may contain spaces, accents and symbols (e.g. "R&D", "ação") and must come back exactly as
  typed.
- The unsaved-changes warning on language switch keeps working as today.

## Out of scope
- **App restart (decided default):** the filter is not restored when the app is closed and reopened; each
  start opens the full list.
- **Add a new post (decided default):** Cancel and Publish on the new-post form keep going to the full
  list, as today, even if the user was on a filtered list.
- Restoring the scroll position in the list.
- Adding a browser-style back button or back shortcut to the window.
- A new "clear category filter" control (already an open question in search-and-filtering.md).
- Changing where Publish/Update land (list vs. the post itself; an existing open question in posts.md).
- Updating the posts.md note about `confirm()` (observation only, see above).

## Open questions
None.
