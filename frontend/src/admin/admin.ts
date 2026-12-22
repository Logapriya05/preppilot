import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, fieldError } from '../api/client';
import type { Difficulty, Page, QuestionDetail, Topic } from '../questions/catalog';

export type Status = QuestionDetail['status'];
export const STATUS: Record<Status, string> = { DRAFT: 'Draft', ACTIVE: 'Live', ARCHIVED: 'Archived' };

export interface AdminTopic extends Topic {
  parentId: string | null;
  position: number;
  active: boolean;
}

export type TopicInput = Omit<AdminTopic, 'id'>;

export interface AdminQuestionSummary {
  id: string;
  title: string;
  difficulty: Difficulty;
  topicIds: string[];
  status: Status;
  sourceType: 'ORIGINAL' | 'EXTERNAL';
  verifiedOn: string;
}

type Content = QuestionDetail['content'] & {
  reviewMinutes: number;
  sourceType: 'ORIGINAL' | 'EXTERNAL';
  licence: string;
  verifiedOn: string;
};

export interface AdminQuestion {
  id: string;
  status: Status;
  contentVersion: number;
  content: Content;
}

export type QuestionInput = Content & { status: Status };

/** The server's date, which is what it compares source checks with. */
export const utcToday = () => new Date().toISOString().slice(0, 10);

/** The server names a field "title" in a change and "question.title" or "topic.name" in a new entry. */
export const entryError = (error: Error | null, field: string) =>
  fieldError(error, field) ?? fieldError(error, `question.${field}`) ?? fieldError(error, `topic.${field}`);

export const useAdminTopics = () =>
  useQuery({ queryKey: ['admin', 'topics'], queryFn: () => api<AdminTopic[]>('GET', '/admin/topics') });

/** The parameters go to the server as they are. */
export const useAdminQuestions = (parameters: string) =>
  useQuery({
    queryKey: ['admin', 'questions', parameters],
    queryFn: () => api<Page<AdminQuestionSummary>>('GET', `/admin/questions?${parameters}`),
    placeholderData: keepPreviousData,
  });

export const useAdminQuestion = (id: string) =>
  useQuery({
    queryKey: ['admin', 'question', id],
    queryFn: () => api<AdminQuestion>('GET', `/admin/questions/${encodeURIComponent(id)}`),
    // Read afresh each time the editor opens, and never swapped for a newer version while someone is typing.
    gcTime: 0,
    staleTime: Infinity,
  });

/** Topic names and questions show on most pages, so a change makes everything read again. */
function useCatalogueChange<T, R>(send: (input: T) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({ mutationFn: send, onSuccess: () => void client.invalidateQueries() });
}

export const useSaveTopic = (saved?: AdminTopic) =>
  useCatalogueChange(({ id, topic }: { id: string; topic: TopicInput }) =>
    saved
      ? api<AdminTopic>('PUT', `/admin/topics/${encodeURIComponent(saved.id)}`, topic)
      : api<AdminTopic>('POST', '/admin/topics', { id, topic }),
  );

export const useSaveQuestion = (saved?: AdminQuestion) =>
  useCatalogueChange(({ id, question }: { id: string; question: QuestionInput }) =>
    saved
      ? api<AdminQuestion>('PUT', `/admin/questions/${encodeURIComponent(saved.id)}?version=${saved.contentVersion}`, question)
      : api<AdminQuestion>('POST', '/admin/questions', { id, question }),
  );

export const useImportQuestions = () =>
  useCatalogueChange((questions: unknown[]) => api<{ imported: number }>('POST', '/admin/questions/import', { questions }));

export const ACTIONS = {
  ACCOUNT_CREATED: 'Account created',
  ACCOUNT_DELETED: 'Account deleted',
  PASSWORD_RESET: 'Password reset',
  PLAN_CREATED: 'Plan started',
  PLAN_UPDATED: 'Plan updated',
  TOPIC_SAVED: 'Topic saved',
  QUESTION_SAVED: 'Question saved',
  QUESTION_ARCHIVED: 'Question archived',
};

export interface AuditEvent {
  at: string;
  action: keyof typeof ACTIONS;
  subject: string;
  /** Missing once that account is deleted. */
  actorId: string | null;
}

export const useHistory = (page: number) =>
  useQuery({
    queryKey: ['admin', 'history', page],
    queryFn: () => api<Page<AuditEvent>>('GET', `/admin/audit?page=${page}&size=50`),
    placeholderData: keepPreviousData,
  });
