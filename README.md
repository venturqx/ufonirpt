# Ufonirpt

A fork of [NewPipe](https://github.com/TeamNewPipe/NewPipe) with recommendations from [Tournesol](https://tournesol.app).

Unofficial. Not affiliated with or endorsed by NewPipe or Tournesol.

![Screenshots](assets/ufonirpt-screens.png)

## Build

Needs JDK 21 and the Android SDK.

```bash
git clone --recurse-submodules https://github.com/venturqx/ufonirpt.git
cd ufonirpt
./gradlew :app:assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`.

If you cloned without `--recurse-submodules`, run `git submodule update --init --recursive` to fetch the extractor fork in `NewPipeExtractor/`.

## License

GPL-3.0-or-later, same as NewPipe. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
