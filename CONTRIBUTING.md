# Contributing

Pull requests are welcome. Open them against `main`. Only the owner merges.

## How

1. For anything bigger than a small fix, open an issue first so we agree on the idea before you write it.
2. Fork the repository on GitHub and make your change in the fork.
3. Keep the pull request small and focused: one change, a test for what changed, no unrelated reformatting.
4. Before you open it:
   - `swift test` and `swiftlint lint` pass (macOS)
   - Android changes build and pass their tests (see the Develop section of the README)
5. Fill in the pull request template.

## Rules for this project

- Keep the macOS widget and the panel on one shared look (`Sources/TidelineUI`); change the theme there once.
- No Spotify branding or assets beyond what the README already describes.
- No personal data in code, tests, screenshots or issues (for example account tokens or private playlists). Use made-up values.

## Licence of your contribution

By opening a pull request you confirm that you wrote the change, or have the right to submit it, and you give the owner a perpetual, worldwide, irrevocable, royalty-free licence to use, modify, sublicense and distribute it as part of this project, under any terms, including this project's licence. You keep the copyright in your contribution. If you do not agree, please do not open a pull request.

## What the licence allows

The code is under the [PolyForm Strict License 1.0.0](LICENSE). You may use it for personal and other noncommercial purposes. You may not share it or make changes to it, with one exception: changing your own fork to prepare a pull request here.

Want to share or modify Tideline for another reason? That needs the owner's written permission. Open an issue and ask.
