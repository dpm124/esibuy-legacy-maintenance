import { Capacitor } from '@capacitor/core';

/**
 * Perfiles de conexión disponibles para ESIBuy:
 * - CABLE_USB: Conexión física por cable USB-C con 'adb reverse' (Recomendado para la DEFENSA en eduroam).
 * - WIFI_AVATEL: Conexión mediante la red Wi-Fi local de casa.
 * - WEB_LOCAL: Conexión en navegador para desarrollo en PC (HTTPS con certificados locales).
 */
export const SERVIDORES_ESIBUY = {
  CABLE_USB: 'http://localhost:8081',
  WIFI_AVATEL: 'http://192.168.18.12:8081',
  WEB_LOCAL: 'https://localhost:8081',
};

// Configuración activa para la aplicación móvil nativa:
// Para conectar por cable USB (adb reverse): SERVIDORES_ESIBUY.CABLE_USB
// Para conectar por Wi-Fi Avatel:            SERVIDORES_ESIBUY.WIFI_AVATEL
const SERVIDOR_MOVIL_PREDETERMINADO = SERVIDORES_ESIBUY.CABLE_USB;

export const environment = {
  servidores: SERVIDORES_ESIBUY,
  backendUrl: Capacitor.isNativePlatform()
    ? (typeof window !== 'undefined' && localStorage.getItem('esibuy_backend_url')) || SERVIDOR_MOVIL_PREDETERMINADO
    : SERVIDORES_ESIBUY.WEB_LOCAL,
};
