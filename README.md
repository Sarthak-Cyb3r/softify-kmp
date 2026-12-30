# Softify (KMP + Rust)

Linux-first Kotlin + Compose Multiplatform music player powered by a pure Rust audio, DSP, matching, and lyrics core (`crates/`).

## Stack
- **UI & App:** Kotlin 2.1 + Compose Multiplatform Desktop (Android target next)
- **Audio / DSP / Crossmix / Matching:** Rust (`crates/sfy-audio`, `crates/sfy-dsp`, `crates/sfy-domain`, `crates/sfy-lyrics`, `crates/sfy-app`, `crates/sfy-capi`)
- **Bridge:** JNA (`SoftifyNativeLibrary.kt`) → `libsoftify_capi.so`
- **Tests:** Separate adversarial test suites in `crates/*/tests/` and `desktopApp/src/test/`

## Credits
Built with inspiration and APIs from [Mochy Music](https://mochy.fun/), [Monochrome](https://github.com/monochrome-music/monochrome), [AutoEq](https://autoeq.app/), [LRCLib](https://github.com/tranxuanthang/lrclib), [SimpMusic](https://github.com/maxrave-dev/SimpMusic), [LyricsPlus](https://github.com/ibratabian17/LyricsPlus), [Unison Lyrics](https://github.com/better-lyrics/unison), [Kurl](https://github.com/johnshields/kurl), and [Redomi](https://github.com/acszo/Redomi).
