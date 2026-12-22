import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { api } from '../api/client';

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';
export const DIFFICULTY: Record<Difficulty, string> = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard' };

export interface Topic {
  id: string;
  name: string;
  description: string;
  learnMinutes: number;
  prerequisites: string[];
}

export interface QuestionSummary {
  id: string;
  title: string;
  difficulty: Difficulty;
  topicIds: string[];
  pattern: string;
  estimatedMinutes: number;
}

export interface QuestionDetail {
  id: string;
  status: 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
  content: {
    title: string;
    statement: string;
    difficulty: Difficulty;
    topicIds: string[];
    pattern: string;
    hints: string[];
    estimatedMinutes: number;
    sourceUrl: string | null;
    attribution: string;
    inputLimits: string | null;
    editorialUrl: string | null;
    prerequisiteQuestionId: string | null;
  };
}

export interface Page<T> {
  items: T[];
  page: number;
  totalItems: number;
  totalPages: number;
}

export interface QuestionFilter {
  topic: string;
  difficulty: string;
  search: string;
  page: number;
}

export const useTopics = () =>
  useQuery({ queryKey: ['topics'], queryFn: () => api<Topic[]>('GET', '/topics'), staleTime: 600_000 });

export function useQuestions(filter: QuestionFilter) {
  const query = new URLSearchParams({ page: String(filter.page) });
  if (filter.topic) query.set('topic', filter.topic);
  if (filter.difficulty) query.set('difficulty', filter.difficulty);
  if (filter.search) query.set('search', filter.search);
  return useQuery({
    queryKey: ['questions', filter],
    queryFn: () => api<Page<QuestionSummary>>('GET', `/questions?${query}`),
    placeholderData: keepPreviousData,
  });
}

export const useQuestion = (id: string) =>
  useQuery({
    queryKey: ['question', id],
    queryFn: () => api<QuestionDetail>('GET', `/questions/${encodeURIComponent(id)}`),
  });
