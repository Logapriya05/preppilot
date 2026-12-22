import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ApiError } from '../api/client';
import { Loaded } from '../components/Loaded';
import { ChangeList } from './ChangeList';
import { type Plan, usePlan } from './plan';
import { type Proposal, useDecision, useProposal } from './replan';
import { facts } from './replanText';
import { findingText } from './text';

function Review({ plan, proposal, onAgain }: { plan: Plan; proposal: Proposal; onAgain: () => void }) {
  const decide = useDecision(plan.id);
  const navigate = useNavigate();
  const { summary, findings } = proposal;
  const possible = proposal.feasibility !== 'INFEASIBLE';
  const same = possible && summary.moved + summary.added + summary.removed === 0;
  const outdated = decide.error instanceof ApiError && ['PREVIEW_OUTDATED', 'PLAN_CHANGED'].includes(decide.error.code);

  function answer(accept: boolean) {
    decide.mutate({ proposalId: proposal.id, accept }, { onSuccess: () => void navigate(accept ? '/plan' : '/home') });
  }

  return (
    <>
      <h1>{same ? 'Your plan is up to date' : possible ? 'Here is your updated plan' : 'The rest doesn’t fit yet'}</h1>
      {possible && !same && (
        <section className="time-left">
          <p><strong>{summary.moved}</strong> moved</p>
          <p><strong>{summary.added}</strong> added</p>
          <p><strong>{summary.removed}</strong> taken out</p>
          <p><strong>{summary.kept}</strong> stay as they are</p>
        </section>
      )}
      <ul className="findings">
        {facts(proposal).map((fact) => <li key={fact}>{fact}</li>)}
        {findings.map((finding) => <li key={finding.code + finding.subject}>{findingText(finding)}</li>)}
      </ul>
      {possible && !same && <p className="lead">Everything you finished stays as it is. Nothing changes until you accept.</p>}
      {decide.error && (
        <p className="alert" role="alert">
          {decide.error.message}{' '}
          {outdated && <button className="link" onClick={onAgain}>Make a new preview</button>}
        </p>
      )}
      <div className="actions after">
        {possible && !same && (
          <>
            <button className="button" disabled={decide.isPending} onClick={() => answer(true)}>
              {decide.isPending ? 'Saving…' : 'Use this plan'}
            </button>
            <button className="button quiet" disabled={decide.isPending} onClick={() => answer(false)}>
              Keep my current plan
            </button>
          </>
        )}
        {!possible && (
          <>
            <Link to="/setup/hours">Add study hours</Link>
            <Link to="/setup/goal">Choose a later date</Link>
            <Link to="/setup/topics">Mark topics you know</Link>
          </>
        )}
        {same && <Link to="/plan">Back to your plan</Link>}
      </div>
      <ChangeList changes={proposal.changes} />
    </>
  );
}

function Preview({ plan, onAgain }: { plan: Plan; onAgain: () => void }) {
  const [requestId] = useState(() => crypto.randomUUID());
  const proposal = useProposal(plan, requestId);
  return <Loaded query={proposal}>{(data) => <Review plan={plan} proposal={data} onAgain={onAgain} />}</Loaded>;
}

export function UpdatePlanPage() {
  const plan = usePlan();
  const [round, setRound] = useState(0);
  return (
    <Loaded query={plan}>
      {(data) =>
        data ? (
          <Preview key={round} plan={data} onAgain={() => void plan.refetch().then(() => setRound(round + 1))} />
        ) : (
          <Navigate to="/plan" replace />
        )
      }
    </Loaded>
  );
}
