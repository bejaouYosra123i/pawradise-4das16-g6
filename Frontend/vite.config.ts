import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  return {
    plugins: [react()],
    server: {
      proxy: {
        '/api': {
          target: env.VITE_API_BASE_URL || 'http://localhost:8888',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
        },
        // Demo only: RabbitMQ guest credentials must never be used in production.
        '/rabbitmq': {
          target: 'http://localhost:15672',
          changeOrigin: true,
          headers: { Authorization: `Basic ${btoa('guest:guest')}` },
          rewrite: (path) => path.replace(/^\/rabbitmq/, ''),
        },
      },
    },
    test: { environment: 'jsdom', setupFiles: './src/test-setup.ts', globals: true },
  };
});
