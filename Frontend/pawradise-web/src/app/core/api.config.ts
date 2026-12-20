// In production the gateway would need a CORS configuration; during development
// the Angular dev-server proxy forwards these prefixes to http://localhost:8888.
export const API = {
  lostFound: '/lost-found/api',
  vetcare:   '/vetcare/api/vetcare',
  adoption:  '/adoption/api',
  rescue:    '/rescue/api/rescue',
  rabbitmq:  '/rabbitmq/api',
  health: {
    lostFound: '/lost-found/actuator/health',
    vetcare:   '/vetcare/actuator/health',
    adoption:  '/adoption/actuator/health',
    rescue:    '/rescue/actuator/health',
  },
} as const;

export function randomAnimalId(): number {
  return 90000 + Math.floor(Math.random() * 9_000_000);
}

export function today(): string {
  return new Date().toISOString().slice(0, 10);
}

export function daysAgo(n: number): string {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return d.toISOString().slice(0, 10);
}
