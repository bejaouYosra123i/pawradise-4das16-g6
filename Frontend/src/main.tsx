import React from 'react';
import { QueryClient } from '@tanstack/query-core';
import { QueryClientProvider } from '@tanstack/react-query';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import AuthControls from './auth/AuthControls';
import { initializeKeycloak, login } from './auth/keycloak';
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

const root = createRoot(rootElement);

async function startApplication() {
  try {
    const authenticated = await initializeKeycloak();
    if (!authenticated) {
      await login();
      return;
    }
  } catch (error) {
    console.error('Keycloak initialization failed.', error);
    root.render(
      <main className="panel error" role="alert">
        <h1>Unable to connect to Keycloak</h1>
        <p>Check that Keycloak is running and the realm and frontend client are configured.</p>
      </main>,
    );
    return;
  }

  root.render(
    <React.StrictMode>
      <QueryClientProvider client={client}>
        <BrowserRouter>
          <AuthControls />
          <App />
        </BrowserRouter>
      </QueryClientProvider>
    </React.StrictMode>,
  );
}

void startApplication();
