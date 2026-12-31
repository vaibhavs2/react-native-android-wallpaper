# react-native-android-wallpaper

Set the Android home and lock screen wallpaper from React Native, directly or through a built-in crop and preview screen.

It is a TurboModule, so calls go through JSI instead of the legacy bridge. Android only: on iOS `isSetWallpaperAllowed()` returns `false`, `getScheduleStatus()` resolves to `null` and the other promises reject.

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

### Scheduled wallpapers

Pass a list of images to get a new wallpaper every day or every week, even when the app is closed. The first one is set right away and the others after 1 AM on the phone's clock. When the list is empty the schedule stops and the last wallpaper stays.

```js
import {
  scheduleWallpapers,
  cancelScheduledWallpapers,
  getScheduleStatus,
} from 'react-native-android-wallpaper';

await scheduleWallpapers(
  [
    'https://example.com/monday.jpg',
    'https://example.com/tuesday.jpg',
    'https://example.com/wednesday.jpg',
  ],
  { frequency: 'DAILY', whichScreen: 'HOME' }
);

const status = await getScheduleStatus();
if (status?.active) {
  console.log(`Wallpaper ${status.current} of ${status.total}`);
}

// Stop. The current wallpaper stays.
await cancelScheduledWallpapers();
```

- `scheduleWallpapers(urls, { frequency, whichScreen })` replaces any earlier schedule and starts again from the first image. Images that were already downloaded for the earlier schedule are reused. `frequency` is `'DAILY'` or `'WEEKLY'`, `whichScreen` is `'BOTH'` by default. It resolves to the status as soon as the schedule is saved, without waiting for the first wallpaper.
- `cancelScheduledWallpapers()` stops the schedule.
- `getScheduleStatus()` resolves to the status, or to `null` if nothing was ever scheduled or the schedule was cancelled.

| Status | Meaning |
| --- | --- |
| `active` | `false` once the last wallpaper has had its day or week |
| `current` | Position of the wallpaper set last, starting at 1, or 0 before the first |
| `remaining` | Number of images still to come |
| `total` | Number of images you passed |
| `nextChangeAt` | Time of the next change in milliseconds, or `null` if nothing is left |
| `endsAt` | Expected end in milliseconds: when a change after the last one would come |

The images are downloaded as soon as you schedule them, or copied from the FastImage cache, so later changes also work offline. They are stored in the app's private files and deleted after use. An image that could not be downloaded ahead of time is downloaded when it is due.

If an image fails, it is skipped and the next one in the list is set instead. If none of them works because of a network or server error, the list is kept and tried again for a few hours, and then again at the next change time. If all of them are permanently broken, such as a 404 or a file that is not an image, the schedule ends.

`scheduleWallpapers` rejects with `E_EMPTY_LIST`, `E_INVALID_FREQUENCY`, `E_INVALID_SCREEN`, or `E_NOT_ALLOWED` if `isSetWallpaperAllowed()` is `false`. All three reject with `E_SCHEDULE` if the schedule cannot be saved or read.

After every change the next one is planned for the next 1 AM, or for a weekly schedule 1 AM a week later, no matter when the change ran:

- If the phone is off at 1 AM, the wallpaper changes soon after it is turned on, and then at 1 AM again. Missed days do not cause several changes in a row.
- If you schedule shortly before 1 AM, the second wallpaper comes shortly after the first.

Limits set by Android:

- Changes are not exactly at 1 AM. Android may delay them to save battery.
- Some phone brands delay background work much longer, or block it until the user allows it in the battery settings.
- Force-stopping the app pauses the schedule until the app is opened again.

The library uses WorkManager, which adds the `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` and `FOREGROUND_SERVICE` permissions. If your app turns off WorkManager's automatic start, it has to provide its own WorkManager configuration.


## Contributing

- [Development workflow](CONTRIBUTING.md#development-workflow)
- [Sending a pull request](CONTRIBUTING.md#sending-a-pull-request)
- [Code of conduct](CODE_OF_CONDUCT.md)

## License

MIT

---

Made with [create-react-native-library](https://github.com/callstack/react-native-builder-bob)
