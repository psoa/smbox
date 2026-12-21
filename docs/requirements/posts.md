# Posts

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). A confirmed planned change to the content and title fields is summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

Smbox exists to capture brainstorming notes quickly. A post is one note: a date, a title (subject),
free-text content and optionally some categories. The user needs to write, read, change and remove
posts, with as little typing as possible to start a new one.

## User stories

- As a user, I want to open the app and land on my list of posts, so that I see my notes immediately.
- As a user, I want the list to stay beside the post I am reading or writing, so that I can move between notes quickly.
- As a user, I want a new post to be pre-filled with today's date and a title like "Brainstorm 24/11/2026", so that I can start writing straight away.
- As a user, I want to tag a post with any number of existing categories while writing or editing it, so that I can organise my notes.
- As a user, I want to read a whole post with its line breaks preserved, so that longer notes stay readable.
- As a user, I want to edit any field of a post, including its date, so that I can fix or extend a note later.
- As a user, I want to delete a post after confirming, so that I don't remove notes by accident.
- As a user, I want a friendly empty state when I have no posts, so that I know how to start.

## Acceptance criteria

### Landing and list

- Given the app has started, when the window loads `/`, then the user is redirected to the post list (`/posts`).
- Given `/posts`, a post, the new-post form or the edit form, then the list is shown beside it (feature [email-layout](../features/email-layout/spec.md); panes and narrow windows: [desktop-shell.md](desktop-shell.md)). On `/posts` the reading pane says "Select a post to read it here."
- Given there are posts, then they appear newest date first, each as a compact row with: the title (one line, cut with an ellipsis), the date in the current language's long format (e.g. "March 15, 2024" / "15 de março de 2024"), at most two lines of the content preview, and the post's category chips (if any). The whole row is one link to the post. Rows have no "Read more" or "Edit".
- Given a post is open or being edited and is in the list, then its row, and no other, is highlighted.
- Given the user opens, edits, saves or cancels a post or switches language with the same filter, then the list keeps its scroll position. A row that would be out of sight is scrolled just into view. A new filter starts at the top.
- Given a post's visible text is longer than 200 characters, then the preview is its first 200 characters followed by "..." (cut to two lines by the row).
- Given the list is shown, then the heading shows the number of posts listed, with "post" when the count is exactly 1 and "posts" otherwise (also for 0).
- Given there are no posts at all and no search or category filter is active, when the list is shown, then an empty state appears ("No posts yet" / "Start writing your first post to begin your journey.") with a "Create Your First Post" button that opens the new-post form.
- Given any page, then a "Write" button (folder pane, or the top bar in a narrow window) opens the new-post form. It keeps the list filter, except on category pages, which have none.

### Create

- Given the user opens the new-post form, then the date field is pre-filled with today's date (computer's local time zone) and the title with "Brainstorm " followed by today's date as `dd/MM/yyyy`, in both languages.
- Given the new-post form, then content is empty and no category is ticked.
- Given at least one category exists, when the form is shown, then every category is listed as a checkbox. Given no categories exist, then the categories section is not shown at all.
- Given the date, title or content is empty, when the user clicks "Publish", then the browser blocks submission (fields are marked `required`). The server also rejects a blank title or content (`PostController.validate`; content with no visible text counts as blank): the form is shown again with the error under the field and the typed input kept.
- Given valid input, when the user clicks "Publish", then the post is saved with exactly the ticked categories and the new post is shown, with the filter kept.
- Given the user clicks "Cancel", then nothing is saved and the list is shown, with its filter.
- Given a category filter is active, then the new-post form still opens with no category ticked.

### View

- Given an existing post, when the user opens it from the list, then the page shows the title, the localised long date, the category chips (if any) and the full content with line breaks and spacing preserved.
- Given the post page, then its action bar offers "Edit" and "Delete", and in a narrow window also "Back to posts". All keep the filter (see [search-and-filtering.md](search-and-filtering.md)).
- Given the open post does not match the filter (e.g. after Publish or Update), then it is still shown, no row is highlighted, and a line above it says it is not in the list, with a "Show in all posts" link.
- Given a post id that does not exist, when its page or edit form is requested, then the response is HTTP 404 and the page shows "Post not found" beside the list, with the filter kept.

### Edit

- Given an existing post, when the user opens "Edit", then the form shows its current date, title, content and has its current categories ticked.
- Given the user changes fields and clicks "Update", then the post is updated (same post, not a copy), its categories are replaced by exactly the ticked set (unticking all removes all categories), and the post is shown, with the filter it was opened from (if any).
- Given a blank title or content, when the user clicks "Update", then the form is shown again with the error, and it keeps the filter for Cancel and a later Update.
- The edit form has no "Preview" button.
- Given the user clicks "Cancel", then nothing is saved and the post is shown, with the filter the form was opened with (if any).

### Unsaved changes

- The title, content, date and ticked categories count. So does a form shown again after a rejected save. Changes undone by hand do not count, nor does an old plain-text post that was only opened.
- Given unsaved changes, when the user clicks a row, a folder, "All posts", the Smbox name, "Write", "Add a new category", clear (x) or "view all posts", or submits a search, then an in-page dialog asks "Discard unsaved changes?". "Keep editing", Escape or a click outside changes nothing. "Discard changes" goes where the user asked.
- Given unsaved changes, when the user switches language, then the "Switch language?" dialog asks instead (see [internationalization.md](internationalization.md)).
- Cancel, Publish, Update, links that open in the system browser, and closing the window never ask.

### Delete

- Given the user is viewing a post, when they click "Delete", then an in-page confirmation dialog (`dialog.js`, not the browser `confirm()`) asks "Are you sure you want to delete this post?" (localised); if confirmed, the post and its category links are removed and the list is shown with an empty reading pane and the filter the post was opened from (if any; "No matches found" when nothing is left). The categories themselves are not affected.
- Given the user cancels the confirmation, then nothing is deleted.
- Delete is available only from the post page, not from the list.
- Given a delete request for a post id that does not exist, then nothing happens and the post list is shown.

## Out of scope

- Rich text, Markdown, attachments or images in content (content is plain text). *Rich text is now a confirmed planned feature; see below.*
- Drafts, autosave, undo or a trash/recycle bin; deletion is permanent.
- Creating a category from inside the post form.
- Pagination of the post list.
- Sorting options other than newest date first.

## Known issues / gaps

- Deletion is a plain link (GET request), not a form POST.
- No server-side validation in the REST API: posts created through it (see [rest-api.md](rest-api.md)) can have an empty or missing title, content or date. The list, search, post page and edit form still open, and an invalid date is shown as stored. (The HTML forms validate a blank title or content on the server; the date is checked by the browser only.)
- The default title ("Brainstorm dd/MM/yyyy") is not translated and always uses the day/month/year order.
- Posts with the same date have no defined secondary order.
- The order of category chips on a post is not defined: the same post was seen as "Work, Ideas" on one page load and "Ideas, Work" on the next. `Post.categories` is a `HashSet`, and nothing sorts it.
- Every post page renders the whole list again, so opening a post gets slower as the number of posts grows (about 0.4 s with 600 posts on the development machine).
- The edit form ticks current categories by comparing the actual objects loaded in the same request (there is no value equality on categories). It works today but is fragile.

## Planned change: rich text content and spell checking (confirmed)

See [rich-text-editing.md](rich-text-editing.md) for the full criteria. Summary of what changes for posts:

- **Content** becomes a rich text editor: headings, bold, italic, strikethrough, highlight, lists, checklists, tables, links, inline code, code blocks and quotes.
- **Title** stays plain text but is spell checked, like the content, in the app's chosen language (English or pt-BR). Misspelled words are underlined, with suggestions, "Ignore" and "Add to my dictionary".
- **Post page:** formatting is rendered (sanitised). Checklists are read-only there. Links open in the system's default browser and never navigate the Smbox window.
- **List preview:** still "first 200 characters + ...", but of **visible text only**. Tables, checklists and highlight show only their text, with no symbols or markup.
- **Existing posts** convert lazily. An old plain-text post looks exactly as today until it is edited and saved. Cancelling an edit leaves it plain.
- **Switching language** while the title or content has unsaved changes shows an in-page warning ("Stay" / "Switch anyway").
- Content stays required. An editor containing only formatting counts as empty.

## Open questions

- ~~Should Delete be fixed for the desktop window (confirm handler or an in-page confirmation)?~~ Answered: Delete uses an in-page confirmation dialog (`dialog.js`), which works in the desktop window.
- ~~Should saving return to the post rather than the list?~~ Answered: yes, Publish and Update show the post.
