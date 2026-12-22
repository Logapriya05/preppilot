import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../api/client';
import type { Difficulty } from '../questions/catalog';

export type TestStatus = 'OPEN' | 'SUBMITTED' | 'EXPIRED';
export type TestType = 'DIAGNOSTIC' | 'TOPIC' | 'MIXED';

export interface TestItem {
  position: number;
  questionId: string;
  title: string;
  statement: string;
  difficulty: Difficulty;
  estimatedMinutes: number;
  solved: boolean | null;
  elapsedSeconds: number | null;
  confidence: number | null;
}

export interface Test {
  id: string;
  type: TestType;
  topicName: string | null;
  status: TestStatus;
  minutes: number;
  startedAt: string;
  /** Counted by the server, so a wrong clock on this device does not matter. */
  secondsLeft: number;
  items: TestItem[];
}

export interface TestSummary {
  id: string;
  type: TestType;
  topicName: string | null;
  status: TestStatus;
  minutes: number;
  startedAt: string;
  solved: number;
  questions: number;
}

export interface TestResult {
  solved: number;
  answered: number;
  questions: number;
  elapsedSeconds: number;
  byTopic: { name: string; solved: number; questions: number }[];
  byDifficulty: { difficulty: Difficulty; solved: number; questions: number }[];
}

export function testTitle({ type, topicName }: { type: TestType; topicName: string | null }): string {
  if (type === 'DIAGNOSTIC') return 'First check';
  return topicName ? `${topicName} test` : 'Mixed test';
}

export const useTests = () =>
  useQuery({ queryKey: ['tests'], queryFn: () => api<TestSummary[]>('GET', '/assessments') });

/** Not refreshed in the background, because the countdown on the page starts from this answer. */
export const useTest = (id: string) =>
  useQuery({
    queryKey: ['test', id],
    queryFn: () => api<Test>('GET', `/assessments/${encodeURIComponent(id)}`),
    refetchOnWindowFocus: false,
  });

export const useTestResult = (id: string) =>
  useQuery({ queryKey: ['test-result', id], queryFn: () => api<TestResult>('GET', `/assessments/${encodeURIComponent(id)}/result`) });

export interface NewTest {
  requestId: string;
  topicId?: string;
  minutes: number;
  taskId?: string;
}

export function useStartTest() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: NewTest) => api<Test>('POST', '/assessments', body),
    onSuccess: (test) => {
      client.setQueryData(['test', test.id], test);
      return client.invalidateQueries({ queryKey: ['tests'] });
    },
  });
}

/** Puts the server's answer in place. A closed test also changes the plan, the revision queue and the progress. */
function useTestChange<T>(id: string, send: (value: T) => Promise<Test>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: send,
    onSuccess: async (test) => {
      client.setQueryData(['test', id], test);
      if (test.status !== 'OPEN') {
        await Promise.all(
          ['tests', 'tasks', 'attempts', 'revision', 'analytics', 'suggestion'].map((key) =>
            client.invalidateQueries({ queryKey: [key] }),
          ),
        );
      }
    },
  });
}

export const useAnswerTest = (id: string) =>
  useTestChange(id, ({ position, ...body }: { position: number; solved: boolean; elapsedSeconds: number; confidence?: number }) =>
    api<Test>('PUT', `/assessments/${id}/answers/${position}`, body),
  );

export const useSubmitTest = (id: string) => useTestChange(id, () => api<Test>('POST', `/assessments/${id}/submit`));
