import { beforeEach, expect, it, jest } from '@jest/globals';
import NativeWallpaper from '../NativeAndroidWallpaper';
import {
  getCropSetWallpaper,
  isSetWallpaperAllowed,
  setWallpaper,
} from '../index';

jest.mock('../NativeAndroidWallpaper', () => ({
  __esModule: true,
  default: {
    isSetWallpaperAllowed: jest.fn(() => true),
    setWallpaper: jest.fn(() => Promise.resolve('Wallpaper Applied!')),
    getCropSetWallpaper: jest.fn(),
  },
}));

const URL = 'https://example.com/image.jpg';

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
