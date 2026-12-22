export interface FieldError {
  field: string;
  message: string;
}

/** A failed request, carrying the server's stable error code. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: FieldError[];

  constructor(status: number, code: string, message: string, fieldErrors: FieldError[] = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

/** The server's message about one form field, if it rejected that field. */
export function fieldError(error: Error | null, field: string): string | undefined {
  return error instanceof ApiError ? error.fieldErrors.find((e) => e.field === field)?.message : undefined;
}

const BASE = '/api/v1';

function csrfCookie(): string | undefined {
  const match = /(?:^|; )XSRF-TOKEN=([^;]+)/.exec(document.cookie);
  return match?.[1] ? decodeURIComponent(match[1]) : undefined;
}

async function csrfToken(): Promise<string> {
  if (!csrfCookie()) await send('GET', '/auth/csrf', {});
  return csrfCookie() ?? '';
}

async function send(method: string, path: string, init: RequestInit): Promise<Response> {
  try {
    return await fetch(BASE + path, { ...init, method, credentials: 'same-origin' });
  } catch {
    throw new ApiError(0, 'NETWORK', 'PrepPilot could not be reached. Check your connection and try again.');
  }
}

async function toError(response: Response): Promise<ApiError> {
  const fallback = 'PrepPilot is not responding properly. Try again in a moment.';
  try {
    const body = (await response.json()) as Partial<{
      code: string;
      message: string;
      fieldErrors: FieldError[];
    }>;
    return new ApiError(response.status, body.code ?? 'UNKNOWN', body.message ?? fallback, body.fieldErrors);
  } catch {
    // Proxies answer with HTML when the server is down.
    return new ApiError(response.status, 'UNKNOWN', fallback);
  }
}

export async function api<T>(method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE', path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (method !== 'GET') headers['X-XSRF-TOKEN'] = await csrfToken();
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await send(method, path, {
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok) throw await toError(response);
  return (response.status === 204 || response.status === 202 ? undefined : await response.json()) as T;
}
