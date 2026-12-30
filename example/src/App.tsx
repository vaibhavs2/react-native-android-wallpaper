import { useState } from 'react';
import { Button, StyleSheet, Text, View } from 'react-native';
import FastImage from 'react-native-fast-image';
import {
  getCropSetWallpaper,
  isSetWallpaperAllowed,
  setWallpaper,
} from 'react-native-android-wallpaper';

// FastImage downloads this one, so the library should reuse the cached file.
const IMAGE = 'https://picsum.photos/id/10/1440/3120.jpg';
// Never displayed, so the library has to download it.
const UNCACHED_IMAGE = 'https://picsum.photos/id/11/1440/3120.jpg';

export default function App() {
  const [status, setStatus] = useState('Idle');

  const apply = async (url: string) => {
    setStatus('Applying…');
    try {
      setStatus(await setWallpaper(url, 'BOTH'));
    } catch (error) {
      const { code, message } = error as Error & { code?: string };
      setStatus(`${code}: ${message}`);
    }
  };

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
