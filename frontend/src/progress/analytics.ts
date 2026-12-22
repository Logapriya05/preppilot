import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import type { Difficulty } from '../questions/catalog';
import type { Mistake } from '../questions/results';

export interface Counts {
  attempts: number;
  independent: number;
  withHints: number;
  withSolution: number;
  unsolved: number;
}

export interface Overview {
  questions: number;
  counts: Counts;
  independentRate: number | null;
  hintRate: number | null;
  byDifficulty: { difficulty: Difficulty; counts: Counts }[];
  medianMinutes: number | null;
  timedAttempts: number;
  timedMinutes: number;
  estimatedMinutes: number;
  tasks: { total: number; done: number; skipped: number; missed: number };
  revision: { dueToday: number; overdue: number; done: number };
  /** Most frequent first, without those never made. */
  mistakes: { mistake: Mistake; count: number }[];
}

export interface TopicProgress {
  topicId: string;
  name: string;
  questionsTried: number;
  questionsInTopic: number;
  mastery: { score: number; confidence: 'PROVISIONAL' | 'FAIR' | 'GOOD'; sampleSize: number } | null;
}

export interface ScorePoint {
  at: string;
  score: number;
}

export interface Week {
  from: string;
  counts: Counts;
  tasksDone: number;
  tasksMissed: number;
}

/** One of the last 14 days. */
export interface Day {
  date: string;
  attempts: number;
  solved: number;
}

export const useOverview = () =>
  useQuery({ queryKey: ['analytics', 'overview'], queryFn: () => api<Overview>('GET', '/analytics/overview') });

export const useTopicProgress = () =>
  useQuery({
    queryKey: ['analytics', 'topics'],
    queryFn: async () => (await api<{ topics: TopicProgress[] }>('GET', '/analytics/topics')).topics,
  });

export const useTrends = () =>
  useQuery({
    queryKey: ['analytics', 'trends'],
    queryFn: () => api<{ weeks: Week[]; days: Day[] }>('GET', '/analytics/trends'),
  });

export const useTopicHistory = (topicId: string) =>
  useQuery({
    queryKey: ['analytics', 'history', topicId],
    queryFn: async () =>
      (await api<{ mastery: ScorePoint[] }>('GET', `/analytics/trends?topic=${encodeURIComponent(topicId)}`)).mastery,
  });
