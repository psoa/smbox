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
- Given any page, then the bottom of the folder pane (or of "Menu" in a narrow window) shows a globe icon with "EN | PT", with the tagline below it, and the active language is highlighted.
- Given the user clicks "PT" (or "EN"), then the **current page** is shown again in that language, with the same post list filter (search and/or category) when there is one (feature [keep-list-filter](../features/keep-list-filter/spec.md)). This holds for every page shown by a GET request: the post list, a post, the edit and new-post forms, and the category list, page and forms. The links carry only `search`, `category` and the new `lang`, never an old `lang` or any other parameter.
- Given a form with unsaved changes (title, content, date or categories, or a category's name or description), when the user picks the other language, then the "Switch language?" dialog asks first. The language already active does nothing.
- Given a form re-rendered after a rejected Update, then switching language loads that post's edit form (`/edit/{id}`, with the filter) in the new language; after a rejected Publish it loads the empty new-post form, with the filter. The rejected input is lost, as the "Switch language?" warning says. Any other page reached by a POST switches to the post list.
- Given the user clicks "PT" (or "EN"), then the choice is stored in `~/smbox/settings.properties` by `FileLocaleResolver` (through `AppSettings`), so it is used for later pages and survives an app restart.
- Given any page URL with `?lang=pt` or `?lang=en`, then that page is shown in that language and the choice is remembered in the same way. Any other `?lang=` value is ignored (the current language stays).
- Given Portuguese is active, then all labels, buttons, tooltips, placeholders, empty states, counts, page titles, confirmation dialogs and the tagline come from the Portuguese message file (e.g. "Todos os Posts", "Escrever", "Excluir", "Um lugar para seus pensamentos").
- Given a post date of 2024-03-15, then it is displayed as "March 15, 2024" in English and "15 de março de 2024" in Portuguese (Java's long date style for the language).
- Every interface text in the templates is a message key that exists in both `messages.properties` (English) and `messages_pt.properties` (Portuguese). The two files currently have the same set of keys.
- "PT" means **Brazilian Portuguese (pt-BR)**, confirmed by the user. The existing Portuguese texts use Brazilian wording (e.g. "Excluir", "Salvar").

## Out of scope

- Languages other than English and Portuguese. European Portuguese (pt-PT) is explicitly out of scope.
- Translating user content.
- Following the operating system or browser language automatically.

## Known issues / gaps

- Texts not translated:
  - The default post title "Brainstorm dd/MM/yyyy".
  - The page title fallback "Smbox - Brainstorm".
  - The window title "Smbox".
  - The "Smbox is already running." dialog (English only, see [desktop-shell.md](desktop-shell.md)).
- The page's HTML `lang` attribute is always `en`, even in Portuguese. Some spell-check approaches use this attribute to pick a language, so it would then be wrong for Portuguese.
- The `date.format` keys in both message files are not used. Date display comes from Java's built-in long format.
- Confirmation messages are inserted into a JavaScript string unescaped, so a translation containing an apostrophe would break the Delete button.

## Planned change: spell-check language and language switching (confirmed)

See [rich-text-editing.md](rich-text-editing.md) for the full criteria. Summary of what it adds to i18n:

- The app language (EN/PT chosen via the switcher or `?lang=`, stored in `~/smbox/settings.properties`) is the **only** source for the spell-check language: English, or **pt-BR** for PT. The operating system's language is never used, also not as a fallback.
- Spell checking covers the post title and content.
- Given the user switches language, then spell checking uses the new language from then on.
- Given the app is restarted, then the last chosen language is used for both the UI and spell checking.
- **Personal dictionaries are per language:** a word added while in English is not accepted in Portuguese, and the other way round.
- **Switching language with unsaved changes:** if the post form's title or content has unsaved changes and the user picks a different language, an in-page warning (not a native JS dialog) offers "Stay" or "Switch anyway". With no unsaved changes, the switch is immediate.
- New editor UI texts (toolbar, tooltips, spell-check menu, the switch warning, link messages) are message keys in both files.

## Open questions

- ~~Should switching language keep the user on the current page in general (outside the post form)?~~ Answered: yes, every GET page is kept, with the list filter (keep-list-filter, Decision C2).
- Should the default post title be localised?
