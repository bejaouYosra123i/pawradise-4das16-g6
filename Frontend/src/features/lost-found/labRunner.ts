export type SetupStep = { label: string; run: () => Promise<unknown> };
export type SetupResult = { label: string; ok: boolean; value?: unknown; error?: string };

export async function runSetupSteps(steps: SetupStep[], onStep?: (result: SetupResult) => void): Promise<SetupResult[]> {
  const results: SetupResult[] = [];
  for (const step of steps) {
    try {
      const result = { label: step.label, ok: true, value: await step.run() };
      results.push(result);
      onStep?.(result);
    } catch (error) {
      const result = { label: step.label, ok: false, error: error instanceof Error ? error.message : String(error) };
      results.push(result);
      onStep?.(result);
      break;
    }
  }
  return results;
}
