declare module '@tanstack/query-core' { export class QueryClient { constructor(config?: { defaultOptions?: { queries?: { retry?: boolean | number; staleTime?: number } } }); } }
