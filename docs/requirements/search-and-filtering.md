# Search and category filtering

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). A confirmed planned change for rich text content is summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

As notes pile up, the user needs to find a note by a word they remember, by its date, or by its
category, and to combine those filters.

## User stories

- As a user, I want to type a word and see only posts whose title or content contains it, regardless of upper/lower case, so that I can find a note quickly.
- As a user, I want to search by date (all or part of `YYYY-MM-DD`), so that I can find what I wrote on a day, month or year.
- As a user, I want to see only the posts in one category, so that I can focus on one theme.
- As a user, I want to combine a search with a category filter, so that I can narrow results further.
- As a user, I want to clear my search without losing the category filter, so that I can refine step by step.

## Acceptance criteria

### Text search

- Given the post list, then a search box is shown with the placeholder "Search by title, content, or date (YYYY-MM-DD)...".
- Given the user submits a search term, then the list shows only posts whose title contains the term ignoring case, or whose content contains it ignoring case, or whose stored date (`YYYY-MM-DD`) contains it exactly as typed.
  - Example: "2024-03" matches every post dated March 2024. "15/03/2024" does not match the date, but can match default titles such as "Brainstorm 15/03/2024".
- Given a search, then results stay in newest-date-first order.
- Given a search is active, then the search box keeps the term, a clear (x) button is shown, and a line reads "Found N result(s) for "term"" or, if nothing matched, "No results found for "term"".
- Given a search or category filter is active and nothing matches, then the "No matches found" state is shown with a "view all posts" link that clears both search and category.
- Given an empty search, or one made only of spaces, then no text filtering is applied.
- The term is matched as typed (leading and trailing spaces are not trimmed). It is a plain substring match: there are no operators, multiple words are not matched separately, and accents are not ignored.

### Category filter

- Given the user clicks a category in the sidebar, then only posts that have that category are listed, the category is highlighted in the sidebar, and a "Filtering by category <name>" line is shown.
- Given a category filter is active, when the user searches, then the category filter is kept and both apply (a post must match the search **and** be in the category).
- Given both are active, when the user clicks the clear (x) button, then the search is removed and the category filter is kept.
- Given a search is active, when the user clicks a category in the sidebar, then the search is dropped and only the category filter applies.
- Given a category id that is a positive whole number but does not exist (e.g. a category deleted meanwhile, or an edited URL), then no posts are listed and the "No matches found" state is shown.
- Given a `category` value that is not a positive whole number (e.g. `abc`, `-1`, `0`, `1.5`, empty, or too large for a `Long`), then it is ignored: the list is filtered by the search only (if any), no category is highlighted, no "Filtering by category" line is shown, and the clear (x) button leads to `/posts`. No error page is shown. *(Before keep-list-filter this failed with an HTTP 400 error page.)*
- The post count in the heading reflects the filtered list.

### Keeping the filter (feature [keep-list-filter](../features/keep-list-filter/spec.md))

"Filter" means the active search, the active category, or both.

- Given a filtered list, then each card's title, "Read more" and "Edit" links carry the same filter (`search` and/or `category` in the URL). With no filter they are plain `/{id}` and `/edit/{id}`.
- Given a post opened from a filtered list, then "Back to posts" shows the same filtered list (same term in the search box, the same "Found N result(s)" line and clear (x) button, the same category highlighted with its "Filtering by category" line). Its "Edit" and "Delete" keep the filter too.
- Given an edit form opened with a filter (from a card or from the post page), then "Cancel", "Update" (also after a rejected Update) and "Preview" keep the filter. When the edit means the post no longer matches, the filter is kept anyway and the post is simply not listed.
- Given Delete is confirmed on a post opened from a filtered list, then the filtered list is shown, or the "No matches found" state when nothing is left.
- Given the user switches language (EN/PT), then the current page is shown again in the new language with the same filter (see [internationalization.md](internationalization.md)).
- A search term travels exactly as typed, including spaces (leading, trailing or only spaces), accents and symbols such as `&`, `%`, `#`, `+`, `=`, `?`, `/` and quotes (e.g. `R&D 100% #1`, `ação + reação`), and the list shows the same results as the original search. An empty search is not carried.
- A positive numeric category id travels even if the category does not exist (the list then shows "No matches found"). An invalid `category` value is dropped from every link and redirect.
- Unchanged on purpose: the new-post form ("Write", "Add a new post", "Create Your First Post") does not carry the filter, so its Cancel and Publish go to the full list; the sidebar categories, the "Smbox" logo, "view all posts" and the clear (x) button change the filter as before; the filter is not restored after an app restart.
- The filter lives only in the URL (whitelisted `search` and `category` parameters, re-validated on every request). No other parameter is copied, and no link or redirect can point outside the app.

### Implementation constraint (as built)

- Filtering happens in the app after loading **all** posts sorted by date descending, not in the database.

## Out of scope

- Full-text ranking, highlighting of matches, fuzzy or accent-insensitive search.
- Filtering by several categories at once, or by "no category".
- Searching category names or descriptions.
- Saved searches.

## Known issues / gaps

- Search and filtering run in memory over every post, so they will slow down as the number of posts grows.
- A post with a missing title or content (only possible via the REST API) makes any non-empty search fail with an error page.
- A search of only spaces is ignored for filtering, but the page still says "Found N result(s) for "   "" and shows the clear button.
- Date matching is case- and format-sensitive. Only the `YYYY-MM-DD` form matches, even though dates are displayed in a long localised format (e.g. "March 15, 2024").
- There is no visible control to remove a category filter other than "view all posts" (shown only when nothing matches) or clicking the "Smbox" logo.
- The post page and edit form do not highlight the carried category in the sidebar; only the list does.

## Planned change: searching rich text content (confirmed)

See [rich-text-editing.md](rich-text-editing.md). When post content can hold formatting:

- Content search matches the **visible text** only. Words that appear only in markup (e.g. `strong`, `href`, `li`, `mark`, `table`, `**`) never cause a match.
- **Tables:** text in any cell is found. Table structure (borders, pipes, tags) is never matched. A term spanning two cells is not required to match.
- **Checklists:** item text is found whether the item is checked or not. Checkbox markers (e.g. "[x]") are not searchable text.
- **Highlight:** highlighted words are found like any other text, including partly highlighted words.
- Text with special characters (e.g. "R&D", "<", accented letters) is found when typed as displayed, whatever the stored encoding.
- Old plain-text posts (not edited since the upgrade) are searched exactly as today.
- Title and date search, the category filter and their combination stay as described above.
- Because search runs in memory over raw content today, extracting visible text for every post on every search makes the existing performance gap worse. This is a risk for smbox-architect.

## Open questions

- Should the search also match the date as displayed (localised format)?
- Should there be an explicit "clear category filter" control?
