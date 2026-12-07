
import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const proxyTarget =
    env.VITE_API_PROXY_TARGET || 'http://localhost:8080';

  const apiProxy = {
    '/api': {
      target: proxyTarget,
      changeOrigin: true,
    },
  };

  return {
    plugins: [react()],

    server: {
      port: 5173,
      proxy: apiProxy,
    },

    preview: {
      host: '0.0.0.0',
      port: 4173,
      proxy: apiProxy,
    },
  };
});
