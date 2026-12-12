# Posts

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). A confirmed planned change to the content and title fields is summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

Smbox exists to capture brainstorming notes quickly. A post is one note: a date, a title (subject),
free-text content and optionally some categories. The user needs to write, read, change and remove
posts, with as little typing as possible to start a new one.

## User stories

- As a user, I want to open the app and land on my list of posts, so that I see my notes immediately.
- As a user, I want a new post to be pre-filled with today's date and a title like "Brainstorm 24/11/2026", so that I can start writing straight away.
- As a user, I want to tag a post with any number of existing categories while writing or editing it, so that I can organise my notes.
- As a user, I want to read a whole post with its line breaks preserved, so that longer notes stay readable.
- As a user, I want to edit any field of a post, including its date, so that I can fix or extend a note later.
- As a user, I want to delete a post after confirming, so that I don't remove notes by accident.
- As a user, I want a friendly empty state when I have no posts, so that I know how to start.

## Acceptance criteria

### Landing and list

- Given the app has started, when the window loads `/`, then the user is redirected to the post list (`/posts`).
- Given there are posts, when the post list is shown, then posts appear newest date first, each as a card with: the title (links to the post), the date in the current language's long format (e.g. "March 15, 2024" / "15 de março de 2024"), a content preview, the post's category chips (if any), a "Read more" link and an "Edit" button.
- Given a post's content is longer than 200 characters, when it is shown in the list, then only the first 200 characters are shown followed by "...". Content of 200 characters or fewer is shown in full.
- Given the list is shown, then the heading shows the number of posts listed, with "post" when the count is exactly 1 and "posts" otherwise (also for 0).
- Given there are no posts at all and no search or category filter is active, when the list is shown, then an empty state appears ("No posts yet" / "Start writing your first post to begin your journey.") with a "Create Your First Post" button that opens the new-post form.
- Given any page, then a "Write" button (list page) and the sidebar link "Add a new post" (every page) open the new-post form.

### Create

- Given the user opens the new-post form, then the date field is pre-filled with today's date (computer's local time zone) and the title with "Brainstorm " followed by today's date as `dd/MM/yyyy`, in both languages.
- Given the new-post form, then content is empty and no category is ticked.
- Given at least one category exists, when the form is shown, then every category is listed as a checkbox. Given no categories exist, then the categories section is not shown at all.
- Given the date, title or content is empty, when the user clicks "Publish", then the browser blocks submission (fields are marked `required`). The server also rejects a blank title or content (`PostController.validate`; content with no visible text counts as blank): the form is shown again with the error under the field and the typed input kept.
- Given valid input, when the user clicks "Publish", then the post is saved with exactly the ticked categories and the user is returned to the post list (not to the new post).
- Given the user clicks "Cancel", then nothing is saved and the post list is shown.
- The new-post form never carries a list filter: Cancel and Publish always go to the full list, even when the form was opened from a filtered list.

### View

- Given an existing post, when the user opens it (title or "Read more"), then the page shows the title, the localised long date, the category chips (if any) and the full content with line breaks and spacing preserved.
- Given the post page, then it offers "Back to posts", "Edit" and "Delete".
- Given the post was opened from a filtered list (search and/or category), then "Back to posts" returns to the list with that filter, and "Edit" and "Delete" keep it (see [search-and-filtering.md](search-and-filtering.md)). With no filter, "Back to posts" shows the full list.
- Given a post id that does not exist, when its page is requested, then the request fails with a generic error page (no friendly message).

### Edit

- Given an existing post, when the user opens "Edit", then the form shows its current date, title, content and has its current categories ticked.
- Given the user changes fields and clicks "Update", then the post is updated (same post, not a copy), its categories are replaced by exactly the ticked set (unticking all removes all categories), and the user is returned to the post list, with the filter the post was opened from (if any). If the post no longer matches that filter, it is simply not listed.
- Given a blank title or content, when the user clicks "Update", then the form is shown again with the error, and it keeps the filter for Cancel, Preview and a later Update.
- Given the user clicks "Preview" on the edit form, then the saved version of the post is shown (with the filter the form was opened with); unsaved changes in the form are discarded without warning.
- Given the user clicks "Cancel", then nothing is saved and the post list is shown, with the filter the form was opened with (if any).

### Delete

- Given the user is viewing a post, when they click "Delete", then an in-page confirmation dialog (`dialog.js`, not the browser `confirm()`) asks "Are you sure you want to delete this post?" (localised); if confirmed, the post and its category links are removed and the post list is shown, with the filter the post was opened from (if any; "No matches found" when nothing is left). The categories themselves are not affected.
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
- No server-side validation in the REST API: posts created through it (see [rest-api.md](rest-api.md)) can have an empty or missing title, content or date, which can break the list, search and date display. (The HTML forms validate a blank title or content on the server; the date is checked by the browser only.)
- A missing post id shows a generic error page instead of a "not found" message.
- "Preview" on the edit form shows the last saved version, not the edits in progress.
- After saving, the user lands on the list, not on the post just written or edited.
- The default title ("Brainstorm dd/MM/yyyy") is not translated and always uses the day/month/year order.
- Posts with the same date have no defined secondary order.
- The order of category chips on a post is not defined (it can vary).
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
- Should saving return to the post rather than the list?
