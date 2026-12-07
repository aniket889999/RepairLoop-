import { useEffect, useState } from 'react';
import { get } from '../api/client';
import type { ClientConfig } from '../api/types';

let cached: Promise<ClientConfig> | undefined;

/** Public server settings (demo mode, email availability), fetched once per page load. */
export function useClientConfig(): ClientConfig | undefined {
  const [config, setConfig] = useState<ClientConfig>();
  useEffect(() => {
    cached ??= get<ClientConfig>('/api/auth/config').catch(() => ({ demoMode: false, emailEnabled: false }));
    void cached.then(setConfig);
  }, []);
  return config;
}

/** Map tiles: set VITE_MAP_TILE_URL to a commercial tile provider for production traffic. */
export const MAP_TILE_URL: string =
  import.meta.env.VITE_MAP_TILE_URL || 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';
export const MAP_ATTRIBUTION: string =
  import.meta.env.VITE_MAP_ATTRIBUTION ||
  '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors';
