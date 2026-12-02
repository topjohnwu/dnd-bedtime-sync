# Project Instructions

## Code Quality and Formatting

- Follow standard Kotlin and Android coding conventions (4-space indentation, clean imports, no unused code or compiler warnings).
- Always verify that all modules (`:common`, `:mobile`, `:wear`) compile cleanly by running `./gradlew assembleDebug`.
- Run `./gradlew lint` to ensure changes are free of new Android Lint warnings or errors.
- Note that `:mobile` and `:wear` must be signed with the same keystore for Wear OS Data Layer communication to work.

## Code Commit Instructions

- **NEVER** commit changes or amend an existing git commit without the user's explicit request or approval.
- Do not stage or commit files automatically as part of automated steps or task conclusions unless explicitly instructed by the user.

### Commit Message Formatting

When explicitly requested to commit changes, format commit messages according to the following rules:

1. **50/72 Rule:**
   - **Subject line:** At most 50 characters. Keep it concise, descriptive, and written in the imperative mood (e.g., `Fix bedtime sync on Pixel Watch`, `Remove unused test templates`).
   - **Blank line:** Always include a blank line between the subject line and the commit body.
   - **Body text:** Wrap body lines at 72 characters maximum. Explain the *what* and *why* behind the change.

2. **Assisted-by Trailer:**
   - Include an `Assisted-by: <Friendly Name of Current Model>` trailer in the commit message body (e.g., `Assisted-by: Gemini 4 Neon`, `Assisted-by: Gemini 3.8 Flash`, `Assisted-by: Claude Opus 5.5`).
   - **Note:** Always specify the underlying LLM model name, NOT the agent framework, runner, or harness name (such as Antigravity, AGY, etc.).

### Example Commit Message

```text
Short summary of changes in 50 characters or less

Detailed explanation of why this change was made and what problems
it solves. Wrap all lines in the message body to at most 72
characters.

Assisted-by: <Friendly Name of Current Model>
```
