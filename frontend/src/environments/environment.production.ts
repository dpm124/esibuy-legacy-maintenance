import { Capacitor } from '@capacitor/core';

/**
 * Perfiles de conexión disponibles para ESIBuy en Producción:
 * - CABLE_USB: Conexión física por cable USB-C con 'adb reverse' (Recomendado para la DEFENSA en eduroam).
 * - WIFI_AVATEL: Conexión mediante la red Wi-Fi local de casa.
 * - PRODUCCION_WEB: Servidor desplegado en la nube para la web de producción.
 */
export const SERVIDORES_ESIBUY = {
  CABLE_USB: 'http://localhost:8081',
  WIFI_AVATEL: 'http://192.168.18.12:8081',
  PRODUCCION_WEB: 'https://proyecto-integrado-f6t4.onrender.com',
};

// Configuración activa para la aplicación móvil nativa:
// Para conectar por cable USB (adb reverse): SERVIDORES_ESIBUY.CABLE_USB
// Para conectar por Wi-Fi Avatel:            SERVIDORES_ESIBUY.WIFI_AVATEL
const SERVIDOR_MOVIL_PREDETERMINADO = SERVIDORES_ESIBUY.CABLE_USB;

export const environment = {
  servidores: SERVIDORES_ESIBUY,
  backendUrl: Capacitor.isNativePlatform()
    ? (typeof window !== 'undefined' && localStorage.getItem('esibuy_backend_url')) || SERVIDOR_MOVIL_PREDETERMINADO
    : SERVIDORES_ESIBUY.PRODUCCION_WEB,
};
