import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';

const ACCOUNT = { id: '1', email: 'asha@example.com', displayName: 'Asha', role: 'CANDIDATE', createdAt: '2026-01-01T00:00:00Z' };

const EMPTY_SETUP = { goalSet: false, targetDate: null, studyDays: 0, totalMinutes: 0, crowdedDay: null };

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
  routes['GET /api/v1/me/setup'] = { status: 200, body: EMPTY_SETUP };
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

describe('setup', () => {
  beforeEach(() => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
  });

  it('shows the time left and warns when the daily target will not fit', async () => {
    routes['GET /api/v1/me/setup'] = {
      status: 200,
      body: {
        goalSet: true, targetDate: '2026-03-02', studyDays: 49, totalMinutes: 11760,
        crowdedDay: { availableMinutes: 90, questions: 5, assumedMinutesPerQuestion: 30 },
      },
    };
    open('/home');
    expect(await screen.findByText('196')).toBeInTheDocument();
    expect(screen.getByText(/2 March 2026/)).toBeInTheDocument();
    expect(screen.getByText(/shortest study day of 1.5 h/)).toBeInTheDocument();
  });

  it('saves the week that was set and moves on to preferences', async () => {
    const minutes = { MONDAY: 60, TUESDAY: 0, WEDNESDAY: 0, THURSDAY: 0, FRIDAY: 0, SATURDAY: 0, SUNDAY: 0 };
    routes['GET /api/v1/me/availability'] = { status: 200, body: { minutes, exceptions: [] } };
    routes['PUT /api/v1/me/availability'] = { status: 200, body: { minutes, exceptions: [] } };
    open('/setup/hours');
    fireEvent.change(await screen.findByLabelText('Tuesday'), { target: { value: '150' } });
    expect(screen.getByText('3.5 h a week')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save and set preferences' }));

    expect(await screen.findByRole('heading', { name: 'How do you like to practise?' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([, init]) => init.method === 'PUT');
    expect(JSON.parse(String(call?.[1].body))).toEqual({ minutes: { ...minutes, TUESDAY: 150 } });
  });

  it('deletes the account only after the password, then says so', async () => {
    routes['POST /api/v1/me/deletion'] = { status: 204 };
    open('/account');
    await userEvent.click(await screen.findByRole('button', { name: 'Delete account' }));
    await userEvent.type(screen.getByLabelText('Enter your password to confirm'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Delete everything' }));
    expect(await screen.findByText('Your account and its data have been deleted.')).toBeInTheDocument();
  });
});

describe('password reset', () => {
  it('sends the token from the link and removes it from the address bar', async () => {
    routes['POST /api/v1/auth/password/reset'] = { status: 204 };
    window.history.replaceState(null, '', '/reset-password#secret-token');
    open('/reset-password');
    await userEvent.type(await screen.findByLabelText('New password'), 'battery-staple-7');
    expect(window.location.hash).toBe('');
    await userEvent.click(screen.getByRole('button', { name: 'Change password' }));

    expect(await screen.findByRole('heading', { name: 'Password changed' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/password/reset'));
    expect(JSON.parse(String(call?.[1].body))).toMatchObject({ token: 'secret-token' });
  });
});
