import AndroidWallpaper from './NativeAndroidWallpaper';

export function multiply(a: number, b: number): number {
  return AndroidWallpaper.multiply(a, b);
}

export type WallpaperScreenType = 'LOCK' | 'HOME' | 'BOTH';

export function isSetWallpaperAllowed() {
  return AndroidWallpaper.isSetWallpaperAllowed();
}

export function setWallpaper(
  imageUrl: string,
  whichScreen: WallpaperScreenType
): Promise<string> {
  return AndroidWallpaper.setWallpaper(imageUrl, whichScreen);
}

export function getCropSetWallpaper(
  imageUrl: string,
  whichScreen: WallpaperScreenType = 'BOTH'
) {
  AndroidWallpaper.getCropSetWallpaper(imageUrl, whichScreen);
}

export type WallpaperFrequency = 'DAILY' | 'WEEKLY';

export type ScheduleOptions = {
  frequency: WallpaperFrequency;
  /** Default 'BOTH'. */
  whichScreen?: WallpaperScreenType;
};

export type ScheduleStatus = {
  /** False once the last wallpaper has had its day or week. */
  active: boolean;
  /** 1-based position of the wallpaper set last, 0 before the first. */
  current: number;
  remaining: number;
  total: number;
  /** In milliseconds, null if nothing is left. */
  nextChangeAt: number | null;
  /** In milliseconds, the expected end: when a change after the last one would come. */
  endsAt: number;
};

/**
 * Sets the first wallpaper now and then one per day or week, after 1 AM on the phone's clock, even
 * when the app is closed. Replaces any earlier schedule. Resolves once the schedule is saved, without waiting for the first wallpaper.
 */
export function scheduleWallpapers(
  urls: string[],
  { frequency, whichScreen = 'BOTH' }: ScheduleOptions
): Promise<ScheduleStatus> {
  return AndroidWallpaper.scheduleWallpapers(urls, frequency, whichScreen);
}

/** Stops the schedule. The current wallpaper stays. */
export function cancelScheduledWallpapers(): Promise<void> {
  return AndroidWallpaper.cancelScheduledWallpapers();
}

/** Resolves to null if nothing was ever scheduled or the schedule was cancelled. */
export function getScheduleStatus(): Promise<ScheduleStatus | null> {
  return AndroidWallpaper.getScheduleStatus();
}
