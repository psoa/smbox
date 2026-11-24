# REST API exposure

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). Items marked **(unverified)** are inferred from framework behaviour and need a quick manual check.

## Problem / goal

Alongside the HTML pages, the app automatically exposes posts and categories as a JSON (HAL) API
through Spring Data REST. Nothing in the UI uses it. It is available for scripting, import/export or
future clients on the same machine.

## User stories

- As a power user, I want to read and change my posts as JSON over HTTP on my own machine, so that I can script imports, exports or bulk edits.
- As a power user, I want the same for categories, so that I can manage them from scripts.

## Acceptance criteria

### Posts (`/api`)

- Given the app is running, then posts are exposed as a collection resource at `/api` with item resources at `/api/{id}`, using HAL JSON with self links and a link to each post's categories.
- Post JSON contains `date`, `subject` and `content`. Categories are represented as links, not embedded.
- Given `GET /api/{id}` for an existing post, then that post is returned as JSON.
- Given `PUT`, `PATCH` or `DELETE` on `/api/{id}`, then the standard Spring Data REST create/update/delete behaviour applies.
- **(unverified)** Given `GET /api` or `POST /api` (exactly one path segment), then the request is likely caught first by the post page route `/{id}` and fails (400 for GET because "api" is not a number, 405 for POST) instead of reaching the REST collection.

### Categories (`/categories`)

- Categories are configured to be exposed at `/categories` and `/categories/{id}`, which are the same paths as the category HTML pages.
- Category JSON contains `name` and `description`. The list of posts in a category is excluded.
- **(unverified)** For paths the HTML controller handles (`GET /categories`, `GET /categories/{id}`), the HTML page is returned, not JSON. For other methods on those paths (`POST /categories`, `PUT/PATCH/DELETE /categories/{id}`), the request most likely fails with 405 instead of reaching the REST API. The category REST resource is therefore effectively hidden or broken.

### Access

- The API is reachable only on `127.0.0.1` on the app's random port for this launch. There is no authentication.

## Out of scope

- Authentication or access control.
- A documented, versioned public API.
- Use of the API by the Smbox UI.

## Known issues / gaps

- **Path overlap:** the category REST resource and the category HTML pages share `/categories`. The HTML controller wins for the routes it defines, so the REST API is effectively unusable for categories.
- **Root route shadowing (unverified):** the post page route `/{id}` matches any single-segment path, including `/api` itself (and e.g. `/favicon.ico`).
- **ID type mismatch:** the posts repository declares its ID as `Integer`, but post IDs are `Long`. The UI works because the repository declares extra `findById(Long)`/`deleteById(Long)` methods (treated as derived queries), and the REST layer relies on Hibernate converting the ID type. It should be `Long`.
- No validation: the API accepts posts without a title, content or date, or with a badly formatted date. Such posts can break the post list, search and date display in the UI.
- The port changes on every launch and is not shown to the user (it can be found in `~/smbox/smbox.log`), so scripting is awkward.
- Any local process, or a web page that guesses the port, can read and modify notes.

## Open questions

- Is the REST API intended to be a feature at all? If not, removing it would close the path overlap and the unauthenticated access. If it is, it should move under a dedicated prefix (e.g. `/api/posts`, `/api/categories`).
