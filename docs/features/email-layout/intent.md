# Intent: E-mail-like layout

- **Author:** Tiago (written by Claude Code, smbox-business-analyst, on 2026-12-21)
- **Status:**  accepted <!-- draft | in review | accepted | rejected | superseded. Only the user sets "accepted". -->

> The user answered all questions on 2026-12-21 (see "Decisions").

## Problem
The user wants to change how the app is presented so that it looks like a desktop e-mail program.

The user did not say what bothers them today. What differs from an e-mail program in the current app:
- The post list, a post and the edit form are separate full pages. Opening a post hides the list, and
  reading several posts means going back to the list each time.
- Posts are large cards, so few fit on the screen.
- Content is a centred column of limited width, leaving empty space in a wide window.

## Proposed outcome
**Three panes, side by side** (D1)
- **Left, categories as folders:** a new "All posts" entry, then the categories, with the selected one
  highlighted. Creating a post or category and the EN/PT switch stay reachable.
- **Middle, post list:** the search box and post count, then compact rows instead of cards: title, date,
  a short preview and the categories. Newest date first, as today. The open post is highlighted.
- **Right, reading pane:** clicking a row shows the post there, with Edit and Delete, while the list stays
  visible. With no post selected, it shows a short "select a post" message.
- The list and the reading pane scroll separately. Opening a post does not send the list back to the top.
- The panes use the full window width.

**Writing and editing** (D2)
- "Write" and "Edit" open the form in the reading pane's place, with the list still visible.
- After Publish or Update, the saved post is shown in the reading pane (today the user lands on the list
  only). After Cancel on an edit, the post is shown again. After Delete, the pane is empty.
- Leaving a form with unsaved changes by clicking another post, folder or search asks for confirmation
  first (D7). Today only the language switch warns, but a visible list makes accidental clicks more likely.

**Look** (D4)
- E-mail style (compact rows, thin dividers, an action bar) with a blue accent instead of
  today's indigo, on every screen. Smbox keeps its own name and icon.

**Narrow window** (D5)
- One pane at a time: the list, then the post with "Back to posts".

**Kept from today**
- Search and category filters work as now. Opening, editing or deleting a post and switching language
  keep the filter (feature [keep-list-filter](../keep-list-filter/intent.md)).
- If an edited post no longer matches the filter, it leaves the list.
- The "No posts yet" and "No matches found" states remain, in the list pane.
- Category pages keep their function and take on the new look.

## Affected users and systems
- **Screens:** the shared layout, post list, post page, new and edit post forms, and the category list,
  page and forms.
- [posts.md](../../requirements/posts.md): list cards, "Read more", the post page, and where Publish, Update
  and Cancel land. This would answer its open question "Should saving return to the post rather than the
  list?" with yes.
- [search-and-filtering.md](../../requirements/search-and-filtering.md): "All posts" gives a visible way to
  clear the category filter, which is a known gap. "Back to posts" is only needed in a narrow window. The new-post form now keeps the filtered list beside it, which changes a keep-list-filter
  decision (today Cancel and Publish go to the full list) (D6).
- [categories.md](../../requirements/categories.md): the sidebar becomes the folder pane.
- [desktop-shell.md](../../requirements/desktop-shell.md): the window opens at 1200 x 800 by default and can
  be restored as small as 640 x 480, too narrow for three panes (D5).
- [internationalization.md](../../requirements/internationalization.md): new texts, and the language switch
  must keep the current post and filter.
- [rich-text-editing.md](../../requirements/rich-text-editing.md): the editor and its toolbar get less width
  than today's page at some window sizes.

## Constraints
- Offline and local only; same behaviour on Linux and Windows inside the desktop window.
- Every new text in English and Brazilian Portuguese.
- Existing posts and categories are kept unchanged. No new data is stored.
- Editor, spell checking and external links keep working as they do now.
- Confirmations are in-page dialogs, because the desktop window does not support native ones.
- Follows the general layout of e-mail programs without copying any product's name, logo, icons or exact
  colours. No third-party product is named in the app, code or docs (user's request).
- The current colours are a project rule ([desktop-webview.md](../../policies/desktop-webview.md), rule 6).
  D4 replaces the indigo accent, so that rule must be updated with this feature. Green for save/publish
  and red for delete stay.

## Out of scope
- Sending or receiving e-mail, accounts, contacts or a calendar.
- Read/unread, flag/pin, trash and drafts (D3). Deletion stays permanent, after confirmation.
- Nested folders, dragging posts into folders, post counts per folder.
- Selecting several posts at once, new sorting options, new keyboard shortcuts.
- Resizable panes and dark mode.
- Changes to how search matches posts.

## Decisions
Answered by the user on 2026-12-21:
- **D1. Resemblance:** three panes (folders, list, reading pane), with the post opening beside the list.
- **D2. Writing and editing:** in the reading pane, with the list still visible. After saving, the post is
  shown there.
- **D3. E-mail features Smbox does not have:** none in this feature, and no trash.
- **D4. Colours:** a blue accent, as is common in e-mail programs. The user first chose the current
  indigo, then changed it to blue.
- **D5. Narrow window:** one pane at a time (part of the option chosen for D1).
- **D6. New post with a filter active:** the list beside the form stays filtered, also after Cancel or
  Publish. This replaces the keep-list-filter decision to go to the full list.
- **D7. Unsaved changes:** leaving a form with unsaved changes asks for confirmation first.

## Open questions
None.
