import { useMutation, useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { Week } from '../setup/candidate';
import type { Mistake } from './results';

export type Level = 'NEW' | 'SOME' | 'STRONG';

export const LEVELS: { value: Level; label: string }[] = [
  { value: 'NEW', label: 'New to me' },
  { value: 'SOME', label: 'I know the basics' },
  { value: 'STRONG', label: 'Go deep' },
];

export interface Explanation {
  summary: string;
  howItWorks: string;
  example: string;
  commonMistake: string;
}

export interface Complexity {
  time: string;
  space: string;
  reason: string;
  improvement: string;
}

export interface HintRequest {
  questionId: string;
  hintsSeen: number;
  earlierHints: string[];
  code?: string;
  fullSolution: boolean;
}

/** What the AI found in a typed goal. Null means that the text did not say. */
export interface GoalDraft {
  targetDate: string | null;
  minutes: Week | null;
  weakTopics: string[];
}

export const useAiStatus = () =>
  useQuery({
    queryKey: ['ai-status'],
    queryFn: () => api<{ available: boolean }>('GET', '/ai/status'),
    staleTime: 600_000,
    retry: false,
  });

export const useAiHint = () => useMutation({ mutationFn: (body: HintRequest) => api<{ text: string }>('POST', '/ai/hint', body) });

export const useAiExplanation = () =>
  useMutation({ mutationFn: (body: { questionId: string; level: Level }) => api<Explanation>('POST', '/ai/explain', body) });

export const useAiComplexity = () =>
  useMutation({
    mutationFn: (body: { questionId: string; code: string }) => api<Complexity>('POST', '/ai/complexity-review', body),
  });

export const useAiMistake = () =>
  useMutation({ mutationFn: (note: string) => api<{ mistake: Mistake; reason: string }>('POST', '/ai/mistake', { note }) });

export const useAiProgress = () => useMutation({ mutationFn: () => api<{ text: string }>('POST', '/ai/progress-summary') });

export const useAiReasons = (taskId: string) =>
  useMutation({ mutationFn: () => api<{ text: string }>('POST', `/ai/tasks/${taskId}/reasons`) });

export const useAiGoal = () =>
  useMutation({ mutationFn: (body: { text: string; today: string }) => api<GoalDraft>('POST', '/ai/goal', body) });
