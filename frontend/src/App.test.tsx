import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';

const ACCOUNT = { id: '1', email: 'asha@example.com', displayName: 'Asha', role: 'CANDIDATE', createdAt: '2026-01-01T00:00:00Z' };

type Reply = { status: number; body?: unknown };
let routes: Record<string, Reply>;
const fetchMock = vi.fn((url: string, init: RequestInit) => {
  const reply = routes[`${init.method} ${url}`];
  if (!reply) return Promise.reject(new TypeError('Failed to fetch'));
  return Promise.resolve(new Response(reply.body ? JSON.stringify(reply.body) : null, { status: reply.status }));
});

function open(path: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  routes = { 'GET /api/v1/me': { status: 401, body: { code: 'UNAUTHENTICATED', message: 'Sign in to continue.' } } };
  fetchMock.mockClear();
  vi.stubGlobal('fetch', fetchMock);
  document.cookie = 'XSRF-TOKEN=token-1';
});

describe('accounts', () => {
  it('sends a signed-out visitor from the home page to sign in', async () => {
    open('/home');
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
  });

  it('registers, echoes the CSRF token and opens the home page', async () => {
    routes['POST /api/v1/auth/register'] = { status: 201, body: ACCOUNT };
    open('/register');
    await userEvent.type(await screen.findByLabelText('Name'), 'Asha');
    await userEvent.type(screen.getByLabelText('Email'), 'asha@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/register'));
    expect(call?.[1].headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-1' });
  });

  it('shows the server’s message beside the field it rejects', async () => {
    routes['POST /api/v1/auth/register'] = {
      status: 400,
      body: { code: 'VALIDATION_FAILED', message: 'Check the highlighted fields.', fieldErrors: [{ field: 'email', message: 'Enter a valid email address.' }] },
    };
    open('/register');
    await userEvent.type(await screen.findByLabelText('Name'), 'Asha');
    await userEvent.type(screen.getByLabelText('Email'), 'asha@x');
    await userEvent.type(screen.getByLabelText('Password'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText('Enter a valid email address.')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toBeInvalid();
  });

  it('signs out', async () => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    routes['POST /api/v1/auth/logout'] = { status: 204 };
    open('/home');
    await userEvent.click(await screen.findByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
  });

  it('offers a retry when the server cannot be reached', async () => {
    routes = {};
    open('/home');
    expect(await screen.findByRole('alert')).toHaveTextContent('could not be reached');
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument();
  });
});
