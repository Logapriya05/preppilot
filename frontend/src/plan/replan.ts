import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../api/client';
import type { Feasibility, Finding, Plan, Task } from './plan';

export type Trigger =
  | 'INITIAL' | 'DEADLINE_CHANGED' | 'AVAILABILITY_CHANGED' | 'MISSED_TASKS' | 'LOW_PERFORMANCE' | 'HIGH_PERFORMANCE'
  | 'MANUAL_REPLAN';

export interface Change {
  kind: 'KEPT' | 'MOVED' | 'ADDED' | 'REMOVED';
  type: Task['type'];
  topicName: string | null;
  questionTitle: string | null;
  from: string | null;
  to: string | null;
  minutes: number;
  reason: string;
}

export interface Proposal {
  id: string;
  trigger: Trigger;
  feasibility: Feasibility;
  findings: Finding[];
  summary: {
    kept: number;
    moved: number;
    added: number;
    removed: number;
    missed: number;
    deadlineBefore: string | null;
    deadline: string;
    weekMinutesBefore: number | null;
    weekMinutes: number;
    weakerTopics: string[];
    strongerTopics: string[];
  };
  changes: Change[];
  decidedAt: string | null;
}

export const useSuggestion = (planId: string) =>
  useQuery({
    queryKey: ['suggestion', planId],
    queryFn: async () => (await api<{ trigger: Trigger | null }>('GET', `/plans/${planId}/replan/suggestion`)).trigger,
    staleTime: 0,
  });

/** A preview is made once for each visit. The request ID makes a retry return the same one. */
export const useProposal = (plan: Plan, requestId: string) =>
  useQuery({
    queryKey: ['proposal', requestId],
    queryFn: () =>
      api<Proposal>('POST', `/plans/${plan.id}/replan/preview`, { requestId, version: plan.version.number }),
    staleTime: Infinity,
    retry: false,
  });

export const useAcceptedChanges = (planId: string) =>
  useQuery({ queryKey: ['changes', planId], queryFn: () => api<Proposal[]>('GET', `/plans/${planId}/changes`) });

export function useDecision(planId: string) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: ({ proposalId, accept }: { proposalId: string; accept: boolean }) =>
      api<Plan | undefined>('POST', `/plans/${planId}/replan/${accept ? 'accept' : 'reject'}`, { proposalId }),
    onSuccess: () =>
      Promise.all(
        ['plan', 'tasks', 'versions', 'suggestion', 'changes', 'analytics'].map((key) =>
          client.invalidateQueries({ queryKey: [key] }),
        ),
      ),
  });
}
