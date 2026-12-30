# react-native-android-wallpaper

Set the Android home and lock screen wallpaper from React Native, directly or through a built-in crop and preview screen.

It is a TurboModule, so calls go through JSI instead of the legacy bridge. Android only: on iOS `isSetWallpaperAllowed()` returns `false` and `setWallpaper()` rejects.

## Requirements

React Native 0.76 or newer, with the New Architecture (the default since 0.76). The library uses your app's Android Gradle Plugin, Kotlin and SDK versions.

## Installation


```sh
npm install react-native-android-wallpaper
```

The `INTERNET` and `SET_WALLPAPER` permissions are added for you.

## Usage


```js
import {
  isSetWallpaperAllowed,
  setWallpaper,
  getCropSetWallpaper,
} from 'react-native-android-wallpaper';

if (isSetWallpaperAllowed()) {
  try {
    await setWallpaper('https://example.com/image.jpg', 'BOTH');
  } catch (error) {
    console.warn(error.code, error.message);
  }
}

// Let the user crop and preview the image first
getCropSetWallpaper('https://example.com/image.jpg', 'HOME');
```

The screen is `'HOME'`, `'LOCK'` or `'BOTH'`. Images can be `http(s)://`, `file://` or `content://` URLs.

If your app shows images with `react-native-fast-image` (or anything else that uses Glide), pass the same URL and the image is read from its disk cache instead of being downloaded again. Images shown with FastImage's `web` cache mode or React Native's own `<Image>` are downloaded.

`setWallpaper` rejects with one of these codes:

| Code | Meaning |
| --- | --- |
| `E_SET_WALLPAPER` | The image could not be loaded or the system refused it |
| `E_CANCELLED` | A newer `setWallpaper` call replaced this one |
| `E_INVALID_SCREEN` | The screen is not `HOME`, `LOCK` or `BOTH` |
| `E_UNSUPPORTED` | Called on iOS |


## Contributing

- [Development workflow](CONTRIBUTING.md#development-workflow)
- [Sending a pull request](CONTRIBUTING.md#sending-a-pull-request)
- [Code of conduct](CODE_OF_CONDUCT.md)

## License

MIT

---

Made with [create-react-native-library](https://github.com/callstack/react-native-builder-bob)
