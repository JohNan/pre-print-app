# Agent Protocol

## Definition of Done
1. **Formatting & Lint**: Run `mise run fmt` and ensure `mise run lint` (`ktlintCheck`) passes cleanly.
2. **Unit Tests**: All `:core` domain logic, `:app` ViewModels (`StateFlow`), Room DAO/migrations, and Koin `appModule` wiring must have passing JVM/Robolectric tests (`mise run test`).
3. **Architecture Sync**: Update `ARCHITECTURE.md` whenever Room entities, database version, or module boundaries change.
4. **Full Gate**: `mise run verify` must pass before committing or opening a PR.
