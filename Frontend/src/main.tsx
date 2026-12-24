import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { QueryClient } from '@tanstack/query-core';
import { AuthProvider } from './auth/AuthProvider';
import App from './ui/App';
import './styles.css';
import './layout.css';

const client = new QueryClient({
  defaultOptions: { queries: { retry: false, staleTime: 20_000 } },
});

const rootElement = document.getElementById('root');
if (!rootElement) {
  throw new Error('The frontend root element was not found.');
}

createRoot(rootElement).render(
  <React.StrictMode>
    <QueryClientProvider client={client}>
      <AuthProvider>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  </React.StrictMode>,
);
