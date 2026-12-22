import { Link, useNavigate } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { type Preview, useCreatePlan, usePlan, usePreview } from './plan';
import { findingText } from './text';

const TITLES = {
  FEASIBLE: 'Everything fits',
  FEASIBLE_WITH_TRADEOFFS: 'It fits, with something left out',
  INFEASIBLE: 'This doesn’t fit yet',
};

const inHours = (minutes: number) => `${Math.round(minutes / 60)} h`;

function Bar({ label, minutes, longest, kind }: { label: string; minutes: number; longest: number; kind: string }) {
  return (
    <div className="fit-row">
      <span>{label}</span>
      <div className="track plain">
        <i className={kind} style={{ width: `${Math.max(2, (minutes / longest) * 100)}%` }} />
        <b>{inHours(minutes)}</b>
      </div>
    </div>
  );
}

function Review({ preview, replacing }: { preview: Preview; replacing: boolean }) {
  const create = useCreatePlan();
  const navigate = useNavigate();
  const longest = Math.max(preview.availableMinutes, preview.requiredMinutes, preview.wantedMinutes);
  const possible = preview.feasibility !== 'INFEASIBLE';
  return (
    <>
      <h1>{TITLES[preview.feasibility]}</h1>
      <section className="fit review">
        <Bar label="Time you have" minutes={preview.availableMinutes} longest={longest} kind="usable" />
        <Bar label="The basics of every topic" minutes={preview.requiredMinutes} longest={longest} kind="new" />
        <Bar label="Every topic and question, before revision" minutes={preview.wantedMinutes} longest={longest} kind="rest" />
        {possible && (
          <p className="verdict">
            Your plan uses {inHours(preview.plannedMinutes)} and includes {preview.questions} questions.
          </p>
        )}
      </section>
      {preview.findings.length > 0 && (
        <ul className="findings">
          {preview.findings.map((finding) => <li key={finding.code + finding.subject}>{findingText(finding)}</li>)}
        </ul>
      )}
      <p className="small-print">
        Learning and solving times are estimates. The plan keeps a tenth of each day free unless it says otherwise.
      </p>
      {create.error && <p className="alert" role="alert">{create.error.message}</p>}
      {possible ? (
        <div className="actions">
          <button
            className="button" disabled={create.isPending}
            onClick={() =>
              create.mutate({ acceptTradeoffs: true, replaceCurrent: replacing }, { onSuccess: () => void navigate('/home') })
            }
          >
            {create.isPending ? 'Building your plan…' : replacing ? 'Replace my current plan' : 'Start this plan'}
          </button>
          <Link to="/setup/hours">Change my hours</Link>
        </div>
      ) : (
        <>
          <p>To make it fit, do one of these:</p>
          <ul className="findings">
            <li><Link to="/setup/hours">Add study hours</Link></li>
            <li><Link to="/setup/goal">Choose a later interview date</Link></li>
            <li><Link to="/setup/topics">Mark topics you already know</Link></li>
          </ul>
        </>
      )}
    </>
  );
}

export function NewPlanPage() {
  const plan = usePlan();
  const preview = usePreview();
  return (
    <Loaded query={plan}>
      {(current) => (
        <>
          {current && (
            <p className="alert">
              You already have a plan. Starting a new one puts it aside, with its history and pinned days. Your
              results still count. Usually it is better to <Link to="/plan/update">update it</Link> instead.
            </p>
          )}
          <Loaded query={preview}>{(data) => <Review preview={data} replacing={current !== null} />}</Loaded>
        </>
      )}
    </Loaded>
  );
}
