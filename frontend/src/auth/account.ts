import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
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

/** Drops everything cached about the person who was signed in. */
export function forgetAccount(client: QueryClient) {
  // Updating the account first re-renders the guards; clearing the whole cache would not notify them.
  client.setQueryData(KEY, null);
  client.removeQueries({ predicate: (query) => query.queryKey[0] !== KEY[0] });
}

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
    onSuccess: () => forgetAccount(client),
  });
}

export function useRename() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (displayName: string) => api<Account>('PUT', '/me', { displayName }),
    onSuccess: (account) => client.setQueryData(KEY, account),
  });
}

export function useDeleteAccount() {
  const navigate = useNavigate();
  return useMutation({
    mutationFn: (password: string) => api<undefined>('POST', '/me/deletion', { password }),
    // Only leave the signed-in pages here. The start page then forgets the account; doing it now would make the
    // guard send the person to sign in.
    onSuccess: () => void navigate('/', { replace: true, state: { accountDeleted: true } }),
  });
}

export const useForgotPassword = () =>
  useMutation({ mutationFn: (email: string) => api<undefined>('POST', '/auth/password/forgot', { email }) });

export const useResetPassword = () =>
  useMutation({
    mutationFn: (body: { token: string; password: string }) => api<undefined>('POST', '/auth/password/reset', body),
  });
