# DrawDisplay

Android library for drawing text, bitmaps, GIFs, clocks, simple animations, virtual display surfaces, and keypad-driven screens into a bitmap display target.

## Install

With JitPack:

[![](https://jitpack.io/v/jumadi59/DrawDisplay.svg)](https://jitpack.io/#jumadi59/DrawDisplay)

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
    implementation "com.github.jumadi59:DrawDisplay:1.0.3"

    // Required by DrawDisplay at compile/runtime.
    // Keep core private by adding your local AAR/JAR, not as a public Maven dependency.
    implementation files("libs/core-release_1.0.61.jar")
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

DrawDisplay uses the private `com.lib.core` contracts from your local core AAR/JAR. Register a display target through your existing `DeviceManager`:

```kotlin
DeviceManager.helper.displayHelper = myDisplayHelper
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
