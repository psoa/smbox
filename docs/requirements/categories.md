# Categories

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run).

## Problem / goal

Categories let the user group posts by theme. A category has a name and an optional description.
A post can belong to any number of categories and a category can hold any number of posts. Categories
are always visible in the folder pane so the user can jump to the posts in one of them.

## User stories

- As a user, I want to create a category with a name and an optional description, so that I can group related posts.
- As a user, I want to see all my categories, view one, edit it and delete it, so that I can keep my organisation tidy.
- As a user, I want my categories listed in the folder pane on every page, so that I can filter posts by a category with one click.
- As a user, I want to assign several categories to one post, so that a note can belong to more than one theme.

## Acceptance criteria

### Folder pane (feature [email-layout](../features/email-layout/spec.md))

- Given any page, then the folder pane on the left shows "All posts" and then every category's name as a folder link, in storage order (no explicit sorting). In a narrow window the same content is under "Menu" in the top bar.
- Given a long category name, then it is truncated on one line in the folder pane.
- Given there are no categories, then the folder pane shows "No categories yet.".
- Given the user clicks a category in the folder pane, then the post list opens filtered to that category (see [search-and-filtering.md](search-and-filtering.md)) and that category is highlighted. On category pages no folder is highlighted.
- Given any page, then "Add a new category" below the folders opens the new-category form.
- The folder pane has no link to the category list page (`/categories`). It is reached through the "Back to categories" link on a category page or after saving or deleting a category.
- Category pages use the width beside the folder pane and show no post list.

### List and view

- Given categories exist, when the user opens the category list, then each category is shown as a compact row with its name and at most two lines of its description (one link to the category) and an "Edit" button. The heading shows the count, with "category" when the count is exactly 1 and "categories" otherwise.
- Given there are no categories, when the list is shown, then an empty state appears ("No categories yet" / "Create your first category to start organizing your posts.") with a "Create Your First Category" button.
- Given an existing category, when the user opens it, then its name and description are shown (line breaks preserved), with "Back to categories", "Edit" and "Delete". The category page does not list the posts in that category.
- Given a category id that does not exist, when its page is requested, then a generic error page is shown.

### Create and edit

- Given the new-category form, then name is required (checked by the browser) and description is optional.
- Given valid input, when the user clicks "Save" (new) or "Update" (edit), then the category is stored and the category list is shown.
- Given the edit form, when the user clicks "Preview", then the saved version is shown. With unsaved changes a dialog asks first.
- Given the user clicks "Cancel", then nothing is saved and the category list is shown.
- Given the name or description has unsaved changes, when the user clicks another link in the app (including "Preview") or switches language, then the same dialogs ask as on the post forms (see [posts.md](posts.md)). Cancel, Save and Update never ask.
- Two categories may have the same name. Names are not checked for uniqueness.

### Assigning to posts

- Given categories exist, when the user creates or edits a post, then every category is offered as a checkbox and the post keeps exactly the ticked ones (see [posts.md](posts.md)).
- Given a post has categories, then its row in the list and its page show the category names as chips.

### Delete

- Given the user is viewing a category, when they click "Delete" and confirm "Are you sure you want to delete this category?" in the in-page dialog (`dialog.js`), then the category is removed and the category list is shown.
- Given the confirmation is cancelled, then nothing is deleted.
- Deleting a category never deletes posts.

## Out of scope

- Nested or hierarchical categories, colours or icons.
- Ordering or reordering categories.
- Showing post counts per category.
- Merging categories.

## Known issues / gaps

- **Deleting a category that is used by posts is not handled explicitly.** The code does not unlink posts before deleting. SQLite foreign keys are usually not enforced by the JDBC driver, so the delete is expected to succeed and leave orphan rows in the post-category link table. Whether those orphans cause visible errors is unverified.
- Delete is a plain link (GET request).
- The category page does not show its posts; the user has to use the folder pane instead.
- No server-side validation and no uniqueness check on names.
- No link to the category list page in the folder pane.
- `/categories` is also claimed by the automatic REST API (see [rest-api.md](rest-api.md)).

## Open questions

- What should happen to posts when a category they use is deleted? Unlink silently (likely intent), or warn first?
- Should the category list be reachable from the folder pane?
