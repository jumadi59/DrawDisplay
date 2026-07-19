# DrawDisplay

Android library for drawing text, bitmaps, GIFs, clocks, simple animations, virtual display surfaces, and keypad-driven screens into a bitmap display target.

## Install

With JitPack:

```gradle
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url "https://jitpack.io" }
    }
}
```

```gradle
dependencies {
    implementation "com.github.jumadi59:DrawDisplay:1.0.2"
}
```

Or build the AAR locally:

```bash
./gradlew :drawdisplay:assembleRelease
```

The generated AAR is written to:

```text
drawdisplay/build/outputs/aar/drawdisplay-release.aar
```

## Basic Usage

Register a display target:

```kotlin
DrawDisplayManager.displayHelper = myDisplayHelper
```

Render text:

```kotlin
val drawText = DrawText("HELLO")
drawText.draw(myDisplayHelper)
```

Animated renderers can be stopped with:

```kotlin
drawDisplay.dispose()
```

## License

MIT
