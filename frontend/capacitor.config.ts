import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.esibuy.app',
  appName: 'esiBuy',
  webDir: 'dist/esibuy-frontend/browser',
  server: {
    androidScheme: 'http',
    cleartext: true
  }
};

export default config;