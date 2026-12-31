import { useState } from 'react';
import { Button, StyleSheet, Text, View } from 'react-native';
import FastImage from 'react-native-fast-image';
import {
  cancelScheduledWallpapers,
  getCropSetWallpaper,
  getScheduleStatus,
  isSetWallpaperAllowed,
  scheduleWallpapers,
  setWallpaper,
} from 'react-native-android-wallpaper';

// FastImage downloads this one, so the library should reuse the cached file.
const IMAGE = 'https://picsum.photos/id/10/1440/3120.jpg';
// Never displayed, so the library has to download it.
const UNCACHED_IMAGE = 'https://picsum.photos/id/11/1440/3120.jpg';
const SCHEDULE = [12, 13, 14].map(
  (id) => `https://picsum.photos/id/${id}/1440/3120.jpg`
);

export default function App() {
  const [status, setStatus] = useState('Idle');

  const run = async (action: () => Promise<unknown>) => {
    setStatus('Working…');
    try {
      setStatus(JSON.stringify((await action()) ?? null));
    } catch (error) {
      const { code, message } = error as Error & { code?: string };
      setStatus(`${code}: ${message}`);
    }
  };

  const apply = (url: string) => run(() => setWallpaper(url, 'BOTH'));

  return (
    <View style={styles.container}>
      <Text>Allowed: {String(isSetWallpaperAllowed())}</Text>
      <Text>{status}</Text>
      <FastImage source={{ uri: IMAGE }} style={styles.image} />
      <Button title="Set wallpaper" onPress={() => apply(IMAGE)} />
      <Button
        title="Set uncached wallpaper"
        onPress={() => apply(UNCACHED_IMAGE)}
      />
      <Button
        title="Crop and set"
        onPress={() => getCropSetWallpaper(IMAGE, 'BOTH')}
      />
      <Button title="Try a bad URL" onPress={() => apply('not-a-url')} />
      <Button
        title="Schedule daily"
        onPress={() =>
          run(() => scheduleWallpapers(SCHEDULE, { frequency: 'DAILY' }))
        }
      />
      <Button
        title="Schedule weekly"
        onPress={() =>
          run(() => scheduleWallpapers(SCHEDULE, { frequency: 'WEEKLY' }))
        }
      />
      <Button title="Schedule status" onPress={() => run(getScheduleStatus)} />
      <Button
        title="Cancel schedule"
        onPress={() => run(cancelScheduledWallpapers)}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  image: {
    width: 120,
    height: 260,
  },
  container: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
  },
});
