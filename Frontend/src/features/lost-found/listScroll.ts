const positions = new Map<string, number>();
export function rememberListPosition(key: string) { positions.set(key, window.scrollY); }
export function takeListPosition(key: string) {
  const y = positions.get(key);
  positions.delete(key);
  return y;
}
