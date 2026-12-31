# Softify (KMP + Rust)

Linux-first Kotlin + Compose Multiplatform music player powered by a pure Rust audio, DSP, matching, and lyrics core (`crates/`).

## Stack
- **UI & App:** Kotlin 2.1 + Compose Multiplatform Desktop (Android target next)
- **Audio / DSP / Crossmix / Matching:** Rust (`crates/sfy-audio`, `crates/sfy-dsp`, `crates/sfy-domain`, `crates/sfy-lyrics`, `crates/sfy-app`, `crates/sfy-capi`)
- **Bridge:** JNA (`SoftifyNativeLibrary.kt`) → `libsoftify_capi.so`
- **Tests:** Separate adversarial test suites in `crates/*/tests/` and `desktopApp/src/test/`

## Credits & Design Inspiration
Built with design inspiration, open-source references, and APIs from:
- **[Mochy Music](https://mochy.fun)** — Now Playing, Synced Lyrics, Audio Lab & Reverb preset design inspiration
- **vivizzz007** (Vivi-music) & **MetrolistGroup** (Metrolist) — music player architecture & community inspiration
- **[Monochrome](https://github.com/monochrome-music/monochrome)** — hi-res playback & audio quality references
- **[AutoEq](https://autoeq.app/)** — headphone correction profiles
- **[LRCLIB](https://github.com/tranxuanthang/lrclib)**, **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)**, **[LyricsPlus](https://github.com/ibratabian17/LyricsPlus)**, and **[Unison](https://github.com/better-lyrics/unison)** — synced lyrics providers & formats
- **[Kurl](https://github.com/johnshields/kurl)** and **[Redomi](https://github.com/acszo/Redomi)**
