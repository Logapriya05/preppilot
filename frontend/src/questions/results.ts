import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../api/client';

export type Outcome = 'INDEPENDENT' | 'HINT_ASSISTED' | 'EDITORIAL_ASSISTED' | 'UNSOLVED' | 'ABANDONED';
export type Recall = 'AGAIN' | 'HARD' | 'GOOD' | 'EASY';

export const OUTCOMES: { value: Outcome; label: string }[] = [
  { value: 'INDEPENDENT', label: 'On my own' },
  { value: 'HINT_ASSISTED', label: 'With hints' },
  { value: 'EDITORIAL_ASSISTED', label: 'With the solution' },
  { value: 'UNSOLVED', label: 'Not solved' },
];

export const RECALLS: { value: Recall; label: string }[] = [
  { value: 'AGAIN', label: 'Forgot it' },
  { value: 'HARD', label: 'Hard' },
  { value: 'GOOD', label: 'Good' },
  { value: 'EASY', label: 'Easy' },
];

export const MISTAKES = {
  MISREAD_QUESTION: 'Misread the question',
  WRONG_APPROACH: 'Wrong approach',
  EDGE_CASE: 'Missed an edge case',
  CODING_ERROR: 'Coding error',
  TOO_SLOW: 'Too slow',
};
export type Mistake = keyof typeof MISTAKES;

export const outcomeLabel = (outcome: Outcome) =>
  OUTCOMES.find((item) => item.value === outcome)?.label ?? 'Stopped early';

export interface Attempt {
  id: string;
  outcome: Outcome;
  elapsedSeconds: number | null;
  mistake: Mistake | null;
  note: string | null;
  attemptedAt: string;
}

export interface NewAttempt {
  /** Kept while retrying, so the server counts one attempt even if an answer got lost. */
  requestId: string;
  questionId: string;
  taskId?: string;
  outcome: Outcome;
  hintsUsed: number;
  startedAt?: string;
  solutionSeen?: boolean;
  elapsedSeconds?: number;
  confidence?: number;
  mistake?: Mistake;
  note?: string;
}

export const useQuestionAttempts = (id: string) =>
  useQuery({
    queryKey: ['attempts', id],
    queryFn: () => api<Attempt[]>('GET', `/questions/${encodeURIComponent(id)}/attempts`),
  });

/** A result changes the plan, the revision queue and the progress numbers. */
function useResult<T, R>(send: (value: T) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: send,
    onSuccess: () =>
      Promise.all(
        ['tasks', 'attempts', 'revision', 'analytics', 'suggestion'].map((key) => client.invalidateQueries({ queryKey: [key] })),
      ),
  });
}

export const useRecordAttempt = () => useResult((attempt: NewAttempt) => api<Attempt>('POST', '/attempts', attempt));

export const useRecallTask = () =>
  useResult(({ id, recall }: { id: string; recall: Recall }) => api('POST', `/tasks/${id}/recall`, { recall }));

export const useRecallItem = () =>
  useResult(({ id, recall }: { id: string; recall: Recall }) => api('POST', `/revision/${id}/complete`, { recall }));

export const useMoveRevision = () =>
  useResult(({ id, ...body }: { id: string; dueOn: string; reason: string }) =>
    api('POST', `/revision/${id}/reschedule`, body),
  );
