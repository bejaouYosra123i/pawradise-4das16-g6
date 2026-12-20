import { describe, expect, it } from 'vitest';

describe('English interface copy', () => {
  it('keeps French words and accented characters out of UI source', () => {
    const french = /[éèàêçù]|\b(?:rechercher|près de moi|aucune? observation|revendications|rapprochements|lieu et dates|marques distinctives|perdu le|signalé le)\b/i;
    const sources = (import.meta as ImportMeta & { glob: (pattern: string, options: object) => Record<string, unknown> })
      .glob('../**/*.{ts,tsx}', { eager: true, query: '?raw', import: 'default' }) as Record<string, string>;
    const violations = Object.entries(sources)
      .filter(([path]) => !path.includes('/api/') && !path.endsWith('/en.ts') && !path.includes('.test.'))
      .filter(([, text]) => french.test(text))
      .map(([path]) => path);
    expect(violations).toEqual([]);
  });
});
