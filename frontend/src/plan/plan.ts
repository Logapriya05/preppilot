import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, ApiError } from '../api/client';
import type { Difficulty } from '../questions/catalog';

export type TaskStatus = 'PENDING' | 'DONE' | 'SKIPPED';
export type Feasibility = 'FEASIBLE' | 'FEASIBLE_WITH_TRADEOFFS' | 'INFEASIBLE';

export interface Finding {
  code: string;
  amount: number;
  subject: string | null;
}

export interface Preview {
  feasibility: Feasibility;
  findings: Finding[];
  availableMinutes: number;
  requiredMinutes: number;
  wantedMinutes: number;
  plannedMinutes: number;
  questions: number;
}

export interface Version {
  number: number;
  feasibility: Feasibility;
  findings: Finding[];
  startsOn: string;
  endsOn: string;
  availableMinutes: number;
  plannedMinutes: number;
  createdAt: string;
}

export interface Plan {
  id: string;
  targetRole: string;
  today: string;
  version: Version;
}

export interface Task {
  id: string;
  date: string;
  sequence: number;
  type: 'LEARN' | 'PRACTICE' | 'REVISION' | 'ASSESSMENT';
  topicId: string | null;
  topicName: string | null;
  questionId: string | null;
  questionTitle: string | null;
  difficulty: Difficulty | null;
  estimatedMinutes: number;
  status: TaskStatus;
  pinned: boolean;
  reasons: string[];
}

/** The active plan, or null before one is made. */
export function usePlan() {
  return useQuery({
    queryKey: ['plan'],
    queryFn: async (): Promise<Plan | null> => {
      try {
        return await api<Plan>('GET', '/plans/active');
      } catch (error) {
        if (error instanceof ApiError && error.code === 'NO_ACTIVE_PLAN') return null;
        throw error;
      }
    },
  });
}

export const useTasks = (planId: string) =>
  useQuery({ queryKey: ['tasks', planId], queryFn: () => api<Task[]>('GET', `/plans/${planId}/tasks`) });

/** Every version of a plan, newest first. */
export const useVersions = (planId: string) =>
  useQuery({ queryKey: ['versions', planId], queryFn: () => api<Version[]>('GET', `/plans/${planId}/versions`) });

export const useVersionTasks = (planId: string, version: number) =>
  useQuery({
    queryKey: ['tasks', planId, version],
    queryFn: () => api<Task[]>('GET', `/plans/${planId}/tasks?version=${version}`),
  });

/** Never cached, because any change to the setup can change the answer. */
export const usePreview = () =>
  useQuery({
    queryKey: ['preview'],
    queryFn: () => api<Preview>('POST', '/plans/feasibility'),
    staleTime: 0,
    gcTime: 0,
    retry: false,
  });

export function useCreatePlan() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: { acceptTradeoffs: boolean; replaceCurrent: boolean }) => api<Plan>('POST', '/plans', body),
    onSuccess: (plan) => client.setQueryData(['plan'], plan),
  });
}

/** Changes one task and puts the server's answer straight into the list. */
export function useTaskChange(planId: string) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ id, change }: { id: string; change: { status: TaskStatus } | { pinned: boolean } }) =>
      'status' in change
        ? api<Task>('PATCH', `/tasks/${id}/status`, change)
        : api<Task>('POST', `/tasks/${id}/pin`, change),
    onSuccess: (updated) =>
      client.setQueryData<Task[]>(['tasks', planId], (tasks) =>
        tasks?.map((task) => (task.id === updated.id ? updated : task)),
      ),
  });
}
