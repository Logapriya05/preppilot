import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, ApiError } from '../api/client';

export interface Account {
  id: string;
  email: string;
  displayName: string;
  role: 'CANDIDATE' | 'ADMIN';
  createdAt: string;
}

export interface Credentials {
  email: string;
  password: string;
}

export interface Registration extends Credentials {
  displayName: string;
}

const KEY = ['me'];

/** The signed-in account, or null when nobody is signed in. */
export function useAccount() {
  return useQuery({
    queryKey: KEY,
    queryFn: async (): Promise<Account | null> => {
      try {
        return await api<Account>('GET', '/me');
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) return null;
        throw error;
      }
    },
  });
}

export function useLogin() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: Credentials) => api<Account>('POST', '/auth/login', body),
    onSuccess: (account) => client.setQueryData(KEY, account),
  });
}

export function useRegister() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: Registration) => api<Account>('POST', '/auth/register', body),
    onSuccess: (account) => client.setQueryData(KEY, account),
  });
}

export function useLogout() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: () => api<undefined>('POST', '/auth/logout'),
    onSuccess: () => {
      // Updating the account first re-renders the guards; clearing the whole cache would not notify them.
      client.setQueryData(KEY, null);
      client.removeQueries({ predicate: (query) => query.queryKey[0] !== KEY[0] });
    },
  });
}
