import { beforeEach, expect, it, jest } from '@jest/globals';
import NativeWallpaper from '../NativeAndroidWallpaper';
import {
  cancelScheduledWallpapers,
  getCropSetWallpaper,
  getScheduleStatus,
  isSetWallpaperAllowed,
  scheduleWallpapers,
  setWallpaper,
} from '../index';

jest.mock('../NativeAndroidWallpaper', () => ({
  __esModule: true,
  default: {
    isSetWallpaperAllowed: jest.fn(() => true),
    setWallpaper: jest.fn(() => Promise.resolve('Wallpaper Applied!')),
    getCropSetWallpaper: jest.fn(),
    scheduleWallpapers: jest.fn(() => Promise.resolve(mockStatus)),
    cancelScheduledWallpapers: jest.fn(() => Promise.resolve()),
    getScheduleStatus: jest.fn(() => Promise.resolve(null)),
  },
}));

const URL = 'https://example.com/image.jpg';

// Prefixed with "mock" so that the hoisted jest.mock factory may use it.
const mockStatus = {
  active: true,
  current: 0,
  remaining: 2,
  total: 2,
  nextChangeAt: 1,
  endsAt: 3,
};

beforeEach(() => {
  jest.clearAllMocks();
});

it('reports whether the wallpaper can be set', () => {
  expect(isSetWallpaperAllowed()).toBe(true);
});

it('forwards the image and screen and returns the native result', async () => {
  await expect(setWallpaper(URL, 'LOCK')).resolves.toBe('Wallpaper Applied!');
  expect(NativeWallpaper.setWallpaper).toHaveBeenCalledWith(URL, 'LOCK');
});

it('passes on native rejections', async () => {
  jest
    .mocked(NativeWallpaper.setWallpaper)
    .mockRejectedValueOnce(new Error('failed'));
  await expect(setWallpaper(URL, 'HOME')).rejects.toThrow('failed');
});

it('crops for both screens by default', () => {
  getCropSetWallpaper(URL);
  expect(NativeWallpaper.getCropSetWallpaper).toHaveBeenCalledWith(URL, 'BOTH');
});

it('schedules for both screens by default and returns the status', async () => {
  const urls = [URL, URL];
  await expect(scheduleWallpapers(urls, { frequency: 'DAILY' })).resolves.toBe(
    mockStatus
  );
  expect(NativeWallpaper.scheduleWallpapers).toHaveBeenCalledWith(
    urls,
    'DAILY',
    'BOTH'
  );
});

it('schedules for the requested screen', async () => {
  await scheduleWallpapers([URL], { frequency: 'WEEKLY', whichScreen: 'LOCK' });
  expect(NativeWallpaper.scheduleWallpapers).toHaveBeenCalledWith(
    [URL],
    'WEEKLY',
    'LOCK'
  );
});

it('cancels the schedule', async () => {
  await cancelScheduledWallpapers();
  expect(NativeWallpaper.cancelScheduledWallpapers).toHaveBeenCalledTimes(1);
});

it('returns null when nothing is scheduled', async () => {
  await expect(getScheduleStatus()).resolves.toBeNull();
});
