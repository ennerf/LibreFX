# LibreFX

LibreFX is a distribution of OpenJFX 27 with changes that OpenJFX does not have, or does not have yet. It is built from the OpenJFX 27 update sources and published on Maven Central under `io.github.palexdev`.

## What is different

### Text rendering (27.3)

- Grayscale antialiasing by default. LCD is still available as an option.
- Text looks like the native toolkit of each system. On Linux it uses light hinting and quarter pixel positions like GTK 4.
  On Windows it uses the DirectWrite masks with the DirectWrite contrast correction.
- HarfBuzz on Linux and DirectWrite on Windows shape all text, so kerning and ligatures work everywhere.
- Font weights by number, variable fonts, synthetic bold and italic, and the desktop font as `System` on Linux.
- `TextMotion.ANIMATED` (`-fx-text-motion: animated` in CSS) for text that moves or changes size, so that it does not tremble. (like Jetpack Compose)
- Canvas text is drawn at the exact screen scale.
- The software pipeline draws the same text as the GPU pipelines.

Against a native reference, the mean difference per pixel is 10 to 14 (out of 255) with OpenJFX and under 0.6 with LibreFX, on Linux and Windows. Layout of text that was already seen is as fast as in OpenJFX. A line with a word that was never seen before costs about twice as much, because of the native shaping.

<details>
<summary>Comparison on Linux: Montserrat at 12, 13 and 14 px, zoomed 3 times</summary>

![The same text drawn by OpenJFX 27.0.1, LibreFX 27.3 and GTK 4](.github/readme/text-linux.png)

</details>

### Linux

- On Wayland with GTK 4.14 or newer, LibreFX uses the GTK 4 glass from [jfx-wayland](https://github.com/tsayao/jfx-wayland) by Thiago Sayão, with Vulkan, OpenGL and ES2 EGL pipelines. On X11, or with an older GTK 4, it uses the GTK 3 glass.
- The GTK 4 glass reports the fractional steps of high resolution wheels and touchpads, so scrolling is smooth.
- The GTK 3 glass has the window sizing, positioning and state fixes of [openjdk/jfx#2139](https://github.com/openjdk/jfx/pull/2139).
- `StageStyle.EXTENDED` windows have rounded corners and a shadow.

## Known limits

- LibreFX does not fall back to GTK 3 at runtime. If the GTK 4 glass does not work for you, start the application with `-Dglass.platform=gtk`.
- Applications that mix Swing with the GTK look and feel need `-Dglass.platform=gtk`.
- macOS builds and passes the unit tests, but nobody has checked it by hand (I don't have means to test it, sorry Apple guys).
- The `javafx.web` and `javafx.media` modules are not published.

## Usage

Module names and packages are the same as in OpenJFX. Only the Maven group is different.

### Gradle

The [LibreFX Gradle plugin](https://plugins.gradle.org/plugin/io.github.palexdev.librefx) is a fork of the OpenJFX plugin that uses the LibreFX group by default:

```groovy
plugins {
    id 'io.github.palexdev.librefx' version '1.0.1'
}

javafx {
    version = '27.3'
    modules = ['javafx.controls', 'javafx.fxml']
}
```

### Maven

```xml
<dependency>
    <groupId>io.github.palexdev</groupId>
    <artifactId>javafx-controls</artifactId>
    <version>27.3</version>
</dependency>
```

Supported platforms: Linux x64 and aarch64, Windows x64, macOS x64 and aarch64.

## Building

LibreFX builds like OpenJFX, so follow the [OpenJFX build instructions](https://wiki.openjdk.org/display/OpenJFX/Building+OpenJFX). On Linux the GTK 4 glass also needs the GTK 4 development files and `glslc`.

## License

GPL v2 with the Classpath Exception, like OpenJFX. See [LICENSE](LICENSE).
