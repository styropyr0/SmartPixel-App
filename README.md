<img src="docs/icon.png" width="96" alt="">

# SmartPixel Controller

![Android 7.1+](https://img.shields.io/badge/Android-7.1%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF)
[![Release](https://img.shields.io/github/v/release/styropyr0/SmartPixel-App)](https://github.com/styropyr0/SmartPixel-App/releases/latest)
[![Library](https://img.shields.io/github/v/release/styropyr0/SmartPixel?label=SmartPixel%20library)](https://github.com/styropyr0/SmartPixel)
[![Last commit](https://img.shields.io/github/last-commit/styropyr0/SmartPixel-App)](https://github.com/styropyr0/SmartPixel-App/commits/main)

Control a NeoPixel LED panel or strip from your Android phone, over Wi-Fi. The app works with an ESP8266 or ESP32
that runs the RemoteControl example of the [SmartPixel library](https://github.com/styropyr0/SmartPixel).

<p align="center">
  <img src="docs/devices.png" width="240" alt="Devices screen">
  <img src="docs/control.png" width="240" alt="Control screen">
  <img src="docs/draw.png" width="240" alt="Draw screen">
</p>
<p align="center">
  <img src="docs/text.png" width="240" alt="Text screen">
  <img src="docs/settings.png" width="240" alt="Settings screen">
</p>

## Features

- **Effects:** switch between the library's animations and change speed, intensity, colors and palette while they run
- **Draw:** paint on the panel live, or import a picture, GIF or short video with Fit, Fill or Stretch
- **Text:** scrolling messages in several fonts, with a preview
- **Playlist:** put effects in order, name them, and let the board play them by itself
- **Palettes:** make your own color palettes
- **Panel wiring:** set grid or strip, size, data pin and color order from the app, without uploading the sketch again
- **Secure:** boards are paired with a PIN, and everything after that is encrypted

## Getting started

1. Install the [SmartPixel library](https://github.com/styropyr0/SmartPixel#install) in the Arduino IDE.
2. Open *File > Examples > SmartPixel > RemoteControl* and create a file `secrets.h` next to the sketch:

   ```cpp
   #define WIFI_SSID "your network"
   #define WIFI_PASSWORD "your password"
   ```

3. Upload it to your ESP8266 or ESP32 and open the serial monitor at 115200 baud. It shows a 6 digit PIN.
4. Install the APK from the [latest release](https://github.com/styropyr0/SmartPixel-App/releases/latest) and open the app on a phone in the same Wi-Fi network, tap **Scan**, pick the board and enter the PIN.
5. Set your LED count, data pin and color order under *Settings > Panel wiring*.

A board that has no Wi-Fi network to join opens its own, called `SmartPixel-XXXX`. The serial
monitor shows its password. Join it with the phone and scan again.

## Good to know

- GIFs and videos play from the phone, so keep the app open. Videos are cut at 15 seconds.
- After a restart, the board shows text in its built-in font until you send it again from the app.
- If red and green are swapped, change the color order under *Settings > Panel wiring*.

## Build

Open the project in Android Studio, or run:

```sh
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug`. To sign a release build, put a `keystore.properties` file in the
project folder with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew assembleRelease`.
Git ignores that file.

Run the unit tests with `./gradlew testDebugUnitTest`. The end-to-end tests talk to the real firmware code on your computer.
They are skipped unless `SPX_HOST_EXE` points to a build of
[`host_main.cpp`](https://github.com/styropyr0/SmartPixel/blob/master/test/remote/host_main.cpp).

## Built with

- [Prismal](https://github.com/styropyr0/PrismalAGSL) for the glass effects
- [Lottie](https://github.com/airbnb/lottie-android) for the loading animation
- [Inter](licenses/Inter-OFL.txt) and [Phosphor](licenses/Phosphor-MIT.txt) for text and icons

The messages between app and board are described in the
[remote protocol](https://github.com/styropyr0/SmartPixel/blob/master/docs/REMOTE_PROTOCOL.md).
