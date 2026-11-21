import { Capacitor } from '@capacitor/core';

export const environment = {
  // En móvil nativo apunta a la IP local del PC en la WiFi; en navegador usa localhost
  backendUrl: Capacitor.isNativePlatform()
    ? 'http://192.168.18.12:8081'
    : 'http://localhost:8081',
};

