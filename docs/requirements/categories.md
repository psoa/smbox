# Categories

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run).

## Problem / goal

Categories let the user group posts by theme. A category has a name and an optional description.
A post can belong to any number of categories and a category can hold any number of posts. Categories
are always visible in the sidebar so the user can jump to the posts in one of them.

## User stories

- As a user, I want to create a category with a name and an optional description, so that I can group related posts.
- As a user, I want to see all my categories, view one, edit it and delete it, so that I can keep my organisation tidy.
- As a user, I want my categories listed in the sidebar on every page, so that I can filter posts by a category with one click.
- As a user, I want to assign several categories to one post, so that a note can belong to more than one theme.

## Acceptance criteria

### Sidebar

- Given any page, then the left sidebar shows a "Categories" heading with every category's name as a link, in storage order (no explicit sorting).
- Given a long category name, then it is truncated on one line in the sidebar.
- Given there are no categories, then the sidebar shows "No categories yet.".
- Given the user clicks a category in the sidebar, then the post list opens filtered to that category (see [search-and-filtering.md](search-and-filtering.md)) and that category is highlighted in the sidebar.
- Given any page, then the sidebar "Add New" section has "Add a new category", which opens the new-category form.
- The sidebar has no link to the category list page (`/categories`). It is reached through the "Back to categories" link on a category page or after saving or deleting a category.

### List and view

- Given categories exist, when the user opens the category list, then each category is shown as a card with its name (links to the category), its description (if not empty), "View details" and "Edit". The heading shows the count, with "category" when the count is exactly 1 and "categories" otherwise.
- Given there are no categories, when the list is shown, then an empty state appears ("No categories yet" / "Create your first category to start organizing your posts.") with a "Create Your First Category" button.
- Given an existing category, when the user opens it, then its name and description are shown (line breaks preserved), with "Back to categories", "Edit" and "Delete". The category page does not list the posts in that category.
- Given a category id that does not exist, when its page is requested, then a generic error page is shown.

### Create and edit

- Given the new-category form, then name is required (checked by the browser) and description is optional.
- Given valid input, when the user clicks "Save" (new) or "Update" (edit), then the category is stored and the category list is shown.
- Given the edit form, when the user clicks "Preview", then the saved version is shown and unsaved changes are discarded.
- Given the user clicks "Cancel", then nothing is saved and the category list is shown.
- Two categories may have the same name. Names are not checked for uniqueness.

### Assigning to posts

- Given categories exist, when the user creates or edits a post, then every category is offered as a checkbox and the post keeps exactly the ticked ones (see [posts.md](posts.md)).
- Given a post has categories, then its card in the list and its page show the category names as chips.

### Delete

- Given the user is viewing a category, when they click "Delete" and confirm "Are you sure you want to delete this category?", then the category is removed and the category list is shown.
- Given the confirmation is cancelled, then nothing is deleted.
- Deleting a category never deletes posts.

## Out of scope

- Nested or hierarchical categories, colours or icons.
- Ordering or reordering categories.
- Showing post counts per category.
- Merging categories.

## Known issues / gaps

- **Deleting a category that is used by posts is not handled explicitly.** The code does not unlink posts before deleting. SQLite foreign keys are usually not enforced by the JDBC driver, so the delete is expected to succeed and leave orphan rows in the post-category link table. Whether those orphans cause visible errors is unverified.
- Same WebView `confirm()` concern as post deletion: Delete may do nothing in the desktop window (see [posts.md](posts.md)).
- Delete is a plain link (GET request).
- The category page does not show its posts; the user has to use the sidebar filter instead.
- No server-side validation and no uniqueness check on names.
- No sidebar or navigation link to the category list page.
- `/categories` is also claimed by the automatic REST API (see [rest-api.md](rest-api.md)).

## Open questions

- What should happen to posts when a category they use is deleted? Unlink silently (likely intent), or warn first?
- Should the category list be reachable from the sidebar?
