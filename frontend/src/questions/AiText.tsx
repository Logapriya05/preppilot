import type { UseMutationResult } from '@tanstack/react-query';
import { useAiStatus } from './ai';

interface Props {
  label: string;
  request: UseMutationResult<{ text: string }, Error, void>;
}

/** A button that asks the AI for a short text. Nothing shows when AI help is off. */
export function AiText({ label, request }: Props) {
  const status = useAiStatus();
  if (!status.data?.available) return null;
  return (
    <div className="ai-text">
      {!request.data && (
        <button className="link" disabled={request.isPending} onClick={() => request.mutate()}>
          {request.isPending ? 'Thinking…' : label}
        </button>
      )}
      {request.error && <p className="alert" role="alert">{request.error.message}</p>}
      {request.data && (
        <div className="ai-answer" role="status">
          <p>{request.data.text}</p>
          <small>Written by an AI from the facts on this page. It can be wrong, and it changes nothing.</small>
        </div>
      )}
    </div>
  );
}
