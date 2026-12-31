import { TurboModuleRegistry, type TurboModule } from 'react-native';

type WallpaperScreenType = 'LOCK' | 'HOME' | 'BOTH';

type WallpaperFrequency = 'DAILY' | 'WEEKLY';

type ScheduleStatus = {
  active: boolean;
  current: number;
  remaining: number;
  total: number;
  nextChangeAt: number | null;
  endsAt: number;
};

export interface Spec extends TurboModule {
  multiply(a: number, b: number): number;

  isSetWallpaperAllowed(): boolean;

  setWallpaper(
    imageUrl: string,
    whichScreen: WallpaperScreenType
  ): Promise<string>;

  getCropSetWallpaper(imageUrl: string, whichScreen: WallpaperScreenType): void;

  scheduleWallpapers(
    urls: string[],
    frequency: WallpaperFrequency,
    whichScreen: WallpaperScreenType
  ): Promise<ScheduleStatus>;

  cancelScheduledWallpapers(): Promise<void>;

  getScheduleStatus(): Promise<ScheduleStatus | null>;
}

export default TurboModuleRegistry.getEnforcing<Spec>('AndroidWallpaper');
