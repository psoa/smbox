# Internationalization (English / Portuguese)

> Retroactive requirement: describes behaviour as implemented today (verified against the code, not run). A confirmed planned extension (spell-check language tied to the app language, warning on language switch) is summarised at the end; see [rich-text-editing.md](rich-text-editing.md).

## Problem / goal

The user writes in English and Portuguese and wants the app's interface (labels, buttons, messages,
dates) in either language. Post and category content is whatever the user typed and is never translated.

## User stories

- As a user, I want to switch the interface between English and Portuguese with one click, so that I can use the language I prefer.
- As a user, I want dates shown in a natural long format for my language, so that they read naturally.
- As a user, I want the app to start in English unless I choose otherwise, so that the default is predictable.

## Acceptance criteria

- Given no language has been chosen, then the interface is in English, whatever the operating system or browser language.
- Given any page, then the sidebar footer shows a globe icon with "EN | PT", and the active language is highlighted.
- Given the user clicks "PT" (or "EN"), then the post list opens in that language (the user is taken to `/posts`, not kept on the current page), and the choice is remembered in the `smbox-locale` cookie for later pages.
- Given any page URL with `?lang=pt` or `?lang=en`, then that page is shown in that language and the choice is remembered in the same way.
- Given Portuguese is active, then all labels, buttons, placeholders, empty states, counts, page titles, confirmation dialogs and the footer tagline come from the Portuguese message file (e.g. "Todos os Posts", "Escrever", "Excluir", "Um lugar para seus pensamentos").
- Given a post date of 2024-03-15, then it is displayed as "March 15, 2024" in English and "15 de março de 2024" in Portuguese (Java's long date style for the language).
- Every interface text in the templates is a message key that exists in both `messages.properties` (English) and `messages_pt.properties` (Portuguese). The two files currently have the same set of keys.
- "PT" means **Brazilian Portuguese (pt-BR)**, confirmed by the user. The existing Portuguese texts use Brazilian wording (e.g. "Excluir", "Salvar").

## Out of scope

- Languages other than English and Portuguese. European Portuguese (pt-PT) is explicitly out of scope.
- Translating user content.
- Following the operating system or browser language automatically.

## Known issues / gaps

- **The language choice probably does not survive an app restart.** The cookie is a session cookie by default, and the JavaFX WebView keeps cookies in memory, so each launch likely starts in English again. Needs verification. **This now blocks a confirmed requirement:** spell checking must use the last chosen language after a restart, so a reset to English would make a Portuguese writer's text show as full of errors.
- Switching language always goes to the post list, losing the current page, search and category filter. With the planned editor, it would also lose an unsaved draft. The planned change adds a warning for this case (see below).
- Texts not translated:
  - "Clear search" and "Search" button tooltips on the post list.
  - The default post title "Brainstorm dd/MM/yyyy".
  - The page title fallback "Smbox - Brainstorm".
  - The window title "Smbox".
  - The "Smbox is already running." dialog (English only, see [desktop-shell.md](desktop-shell.md)).
- The page's HTML `lang` attribute is always `en`, even in Portuguese. Some spell-check approaches use this attribute to pick a language, so it would then be wrong for Portuguese.
- `?lang=` accepts any value (e.g. `fr`). Texts then fall back to a message file (possibly Portuguese if the computer's language is Portuguese), dates are formatted in that language, and neither EN nor PT is highlighted. **The message fallback can follow the OS language, which conflicts with the confirmed "app language, never OS language" rule.**
- The `date.format` keys in both message files are not used. Date display comes from Java's built-in long format.
- Confirmation messages are inserted into a JavaScript string unescaped, so a translation containing an apostrophe would break the Delete button.

## Planned change: spell-check language and language switching (confirmed)

See [rich-text-editing.md](rich-text-editing.md) for the full criteria. Summary of what it adds to i18n:

- The app language (EN/PT chosen via the switcher or `?lang=`, stored in `smbox-locale`) is the **only** source for the spell-check language: English, or **pt-BR** for PT. The operating system's language is never used, also not as a fallback.
- Spell checking covers the post title and content.
- Given the user switches language, then spell checking uses the new language from then on.
- Given the app is restarted, then the last chosen language is used for both the UI and spell checking. **This requires the language choice to persist across restarts**, which the known issue above says it probably does not today.
- **Personal dictionaries are per language:** a word added while in English is not accepted in Portuguese, and the other way round.
- **Switching language with unsaved changes:** if the post form's title or content has unsaved changes and the user picks a different language, an in-page warning (not a native JS dialog) offers "Stay" or "Switch anyway". With no unsaved changes, the switch is immediate.
- New editor UI texts (toolbar, tooltips, spell-check menu, the switch warning, link messages) are message keys in both files.

## Open questions

- Should switching language keep the user on the current page in general (outside the post form)?
- Should the default post title be localised?
