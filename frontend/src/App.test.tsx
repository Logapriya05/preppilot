import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './App';

const ACCOUNT = { id: '1', email: 'asha@example.com', displayName: 'Asha', role: 'CANDIDATE', createdAt: '2026-01-01T00:00:00Z' };

const EMPTY_SETUP = { goalSet: false, targetDate: null, studyDays: 0, totalMinutes: 0, crowdedDay: null };

type Reply = { status: number; body?: unknown };
let routes: Record<string, Reply>;
const fetchMock = vi.fn((url: string, init: RequestInit) => {
  const reply = routes[`${init.method} ${url}`];
  if (!reply) return Promise.reject(new TypeError('Failed to fetch'));
  return Promise.resolve(new Response(reply.body ? JSON.stringify(reply.body) : null, { status: reply.status }));
});

function open(path: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  routes = { 'GET /api/v1/me': { status: 401, body: { code: 'UNAUTHENTICATED', message: 'Sign in to continue.' } } };
  fetchMock.mockClear();
  vi.stubGlobal('fetch', fetchMock);
  document.cookie = 'XSRF-TOKEN=token-1';
  routes['GET /api/v1/plans/active'] = { status: 404, body: { code: 'NO_ACTIVE_PLAN', message: 'You have no plan yet.' } };
  routes['GET /api/v1/me/setup'] = { status: 200, body: EMPTY_SETUP };
});

describe('accounts', () => {
  it('sends a signed-out visitor from the home page to sign in', async () => {
    open('/home');
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
  });

  it('registers, echoes the CSRF token and opens the home page', async () => {
    routes['POST /api/v1/auth/register'] = { status: 201, body: ACCOUNT };
    open('/register');
    await userEvent.type(await screen.findByLabelText('Name'), 'Asha');
    await userEvent.type(screen.getByLabelText('Email'), 'asha@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/register'));
    expect(call?.[1].headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-1' });
  });

  it('shows the server’s message beside the field it rejects', async () => {
    routes['POST /api/v1/auth/register'] = {
      status: 400,
      body: { code: 'VALIDATION_FAILED', message: 'Check the highlighted fields.', fieldErrors: [{ field: 'email', message: 'Enter a valid email address.' }] },
    };
    open('/register');
    await userEvent.type(await screen.findByLabelText('Name'), 'Asha');
    await userEvent.type(screen.getByLabelText('Email'), 'asha@x');
    await userEvent.type(screen.getByLabelText('Password'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText('Enter a valid email address.')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toBeInvalid();
  });

  it('signs out', async () => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    routes['POST /api/v1/auth/logout'] = { status: 204 };
    open('/home');
    await userEvent.click(await screen.findByRole('button', { name: 'Sign out' }));
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
  });

  it('offers a retry when the server cannot be reached', async () => {
    routes = {};
    open('/home');
    expect(await screen.findByRole('alert')).toHaveTextContent('could not be reached');
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(await screen.findByRole('heading', { name: 'Welcome, Asha' })).toBeInTheDocument();
  });
});

describe('setup', () => {
  beforeEach(() => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
  });

  it('shows the time left and warns when the daily target will not fit', async () => {
    routes['GET /api/v1/me/setup'] = {
      status: 200,
      body: {
        goalSet: true, targetDate: '2026-03-02', studyDays: 49, totalMinutes: 11760,
        crowdedDay: { availableMinutes: 90, questions: 5, assumedMinutesPerQuestion: 30 },
      },
    };
    open('/home');
    expect(await screen.findByText('196')).toBeInTheDocument();
    expect(screen.getByText(/2 March 2026/)).toBeInTheDocument();
    expect(screen.getByText(/shortest study day of 1.5 h/)).toBeInTheDocument();
  });

  it('saves the week that was set and moves on to preferences', async () => {
    const minutes = { MONDAY: 60, TUESDAY: 0, WEDNESDAY: 0, THURSDAY: 0, FRIDAY: 0, SATURDAY: 0, SUNDAY: 0 };
    routes['GET /api/v1/me/availability'] = { status: 200, body: { minutes, exceptions: [] } };
    routes['PUT /api/v1/me/availability'] = { status: 200, body: { minutes, exceptions: [] } };
    open('/setup/hours');
    fireEvent.change(await screen.findByLabelText('Tuesday'), { target: { value: '150' } });
    expect(screen.getByText('3.5 h a week')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save and set preferences' }));

    expect(await screen.findByRole('heading', { name: 'How do you like to practise?' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([, init]) => init.method === 'PUT');
    expect(JSON.parse(String(call?.[1].body))).toEqual({ minutes: { ...minutes, TUESDAY: 150 } });
  });

  it('deletes the account only after the password, then says so', async () => {
    routes['POST /api/v1/me/deletion'] = { status: 204 };
    open('/account');
    await userEvent.click(await screen.findByRole('button', { name: 'Delete account' }));
    await userEvent.type(screen.getByLabelText('Enter your password to confirm'), 'correct-horse-9');
    await userEvent.click(screen.getByRole('button', { name: 'Delete everything' }));
    expect(await screen.findByText('Your account and its data have been deleted.')).toBeInTheDocument();
  });
});

describe('password reset', () => {
  it('sends the token from the link and removes it from the address bar', async () => {
    routes['POST /api/v1/auth/password/reset'] = { status: 204 };
    window.history.replaceState(null, '', '/reset-password#secret-token');
    open('/reset-password');
    await userEvent.type(await screen.findByLabelText('New password'), 'battery-staple-7');
    expect(window.location.hash).toBe('');
    await userEvent.click(screen.getByRole('button', { name: 'Change password' }));

    expect(await screen.findByRole('heading', { name: 'Password changed' })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/password/reset'));
    expect(JSON.parse(String(call?.[1].body))).toMatchObject({ token: 'secret-token' });
  });
});

describe('plan', () => {
  const version = { number: 1, feasibility: 'FEASIBLE', findings: [], startsOn: '2026-03-02', endsOn: '2026-03-20', availableMinutes: 600, plannedMinutes: 60 };
  const plan = { id: 'p1', targetRole: 'SDE-1', today: '2026-03-04', version };
  const task = {
    id: 't1', date: '2026-03-04', sequence: 0, type: 'PRACTICE', topicId: 'hashing', topicName: 'Hashing', questionId: 'q1',
    questionTitle: 'Budget pair', difficulty: 'EASY', estimatedMinutes: 20, status: 'PENDING', pinned: false, reasons: ['WEAK_TOPIC'],
  };

  beforeEach(() => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
  });

  it('shows today’s work and what was missed, and marks a task done', async () => {
    routes['GET /api/v1/plans/active'] = { status: 200, body: plan };
    routes['GET /api/v1/plans/p1/tasks'] = {
      status: 200, body: [{ ...task, id: 't0', date: '2026-03-03', questionTitle: 'Zero sum' }, task],
    };
    routes['POST /api/v1/attempts'] = { status: 201, body: { id: 'a1' } };
    open('/home');
    expect(await screen.findByRole('heading', { name: 'Missed on earlier days' })).toBeInTheDocument();
    const box = screen.getByRole('checkbox', { name: 'Budget pair, done' });
    await userEvent.click(box);
    routes['GET /api/v1/plans/p1/tasks'] = { status: 200, body: [{ ...task, status: 'DONE' }] };
    await userEvent.click(screen.getByRole('button', { name: 'With hints' }));
    expect(await screen.findByRole('checkbox', { name: 'Budget pair, done', checked: true })).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/attempts'));
    expect(JSON.parse(call?.[1].body as string)).toMatchObject({ taskId: 't1', outcome: 'HINT_ASSISTED', hintsUsed: 1 });
  });

  it('asks why a task was skipped, and points out what is due and weak', async () => {
    routes['GET /api/v1/plans/active'] = { status: 200, body: plan };
    routes['GET /api/v1/plans/p1/tasks'] = { status: 200, body: [task] };
    routes['PATCH /api/v1/tasks/t1/status'] = { status: 200, body: { ...task, status: 'SKIPPED', skipReason: null } };
    routes['GET /api/v1/analytics/overview'] = { status: 200, body: { revision: { dueToday: 1, overdue: 2, done: 0 } } };
    routes['GET /api/v1/analytics/topics'] = {
      status: 200,
      body: {
        topics: [
          { topicId: 'graphs', name: 'Graphs', questionsTried: 1, questionsInTopic: 5, mastery: { score: 20, confidence: 'PROVISIONAL', sampleSize: 1 } },
          { topicId: 'hashing', name: 'Hashing', questionsTried: 5, questionsInTopic: 5, mastery: { score: 80, confidence: 'GOOD', sampleSize: 5 } },
        ],
      },
    };
    open('/home');
    expect(await screen.findByText(/Needs work: Graphs, 20 of 100, an early guess/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '3 revisions are due' })).toBeInTheDocument();
    expect(screen.queryByText(/Needs work: Hashing/)).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Skip' }));
    routes['PATCH /api/v1/tasks/t1/status'] = { status: 200, body: { ...task, status: 'SKIPPED', skipReason: 'TOO_HARD' } };
    await userEvent.click(await screen.findByRole('button', { name: 'Too hard' }));
    expect(await screen.findByText(/skipped: too hard/)).toBeInTheDocument();
    const calls = fetchMock.mock.calls.filter(([, init]) => init.method === 'PATCH').map(([, init]) => JSON.parse(String(init.body)) as unknown);
    expect(calls).toEqual([{ status: 'SKIPPED' }, { status: 'SKIPPED', reason: 'TOO_HARD' }]);
  });

  it('sends when the timer started and lets the AI pick the mistake', async () => {
    routes['GET /api/v1/questions/q1/attempts'] = { status: 200, body: [] };
    routes['GET /api/v1/ai/status'] = { status: 200, body: { available: true } };
    routes['GET /api/v1/questions/q1'] = {
      status: 200,
      body: {
        id: 'q1', status: 'ACTIVE',
        content: {
          title: 'Budget pair', statement: 'Find two items.', difficulty: 'EASY', topicIds: ['hashing'], pattern: 'Lookup', hints: [],
          estimatedMinutes: 20, sourceType: 'ORIGINAL', sourceUrl: 'https://leetcode.com/problems/two-sum/', attribution: 'PrepPilot', inputLimits: 'Up to 1000 items',
          editorialUrl: 'https://example.com/why', prerequisiteQuestionId: 'q0', priority: 'MUST',
        },
      },
    };
    routes['POST /api/v1/ai/mistake'] = { status: 200, body: { mistake: 'EDGE_CASE', reason: 'The empty list.' } };
    routes['POST /api/v1/attempts'] = { status: 201, body: { id: 'a1' } };
    open('/questions/q1');
    expect(await screen.findByText('Up to 1000 items')).toBeInTheDocument();
    expect(screen.getByText('Must solve')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Practise a similar problem on LeetCode' }))
      .toHaveAttribute('href', 'https://leetcode.com/problems/two-sum/');
    expect(screen.getByRole('link', { name: 'an earlier question' })).toHaveAttribute('href', '/questions/q0');
    await userEvent.click(screen.getByRole('button', { name: 'Start the timer' }));
    await userEvent.click(screen.getByRole('link', { name: 'Read a full explanation' }));
    expect(screen.queryByRole('radio', { name: 'On my own' })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'With the solution' }));
    await userEvent.type(screen.getByLabelText('Note to yourself (optional)'), 'Forgot the empty list');
    await userEvent.click(screen.getByRole('button', { name: 'Let the AI pick what went wrong' }));
    expect(await screen.findByText(/The AI picked “Missed an edge case”/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Save result' }));
    expect(await screen.findByText(/Saved\. Its next revision/)).toBeInTheDocument();
    const call = fetchMock.mock.calls.find(([url]) => url.endsWith('/attempts') && !url.includes('q1'));
    const body = JSON.parse(String(call?.[1].body)) as Record<string, unknown>;
    expect(body).toMatchObject({ solutionSeen: true, mistake: 'EDGE_CASE', note: 'Forgot the empty list' });
    expect(Date.parse(String(body.startedAt))).toBeLessThanOrEqual(Date.now());
  });

  it('explains an impossible plan and does not offer to start it', async () => {
    routes['POST /api/v1/plans/feasibility'] = {
      status: 200,
      body: {
        feasibility: 'INFEASIBLE', findings: [{ code: 'REQUIRED_WORK_DOES_NOT_FIT', amount: 610, subject: null }],
        availableMinutes: 180, requiredMinutes: 1200, wantedMinutes: 2500, plannedMinutes: 0, questions: 0,
        from: '2026-03-02', to: '2026-03-04', revisionMinutes: 300, testMinutes: 90, basis: { LEVEL: 12, OWN_RATING: 1 },
      },
    };
    open('/plan/new');
    expect(await screen.findByText(/need about 11 more hours/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /plan/ })).not.toBeInTheDocument();
    expect(screen.getByText(/One topic starts from your own rating, which no result confirms yet/)).toBeInTheDocument();
  });

  it('shows hints one at a time and then no longer offers an unaided result', async () => {
    routes['GET /api/v1/questions/q1/attempts'] = { status: 200, body: [] };
    routes['GET /api/v1/questions/q1'] = {
      status: 200,
      body: {
        id: 'q1', status: 'ACTIVE',
        content: {
          title: 'Budget pair', statement: 'Find two items.', difficulty: 'EASY', topicIds: ['hashing'], pattern: 'Lookup',
          hints: ['First thought', 'Second thought'], estimatedMinutes: 20, sourceUrl: null, attribution: 'PrepPilot',
        },
      },
    };
    open('/questions/q1');
    await userEvent.click(await screen.findByRole('button', { name: 'Show the first hint' }));
    expect(screen.getByText('First thought')).toBeInTheDocument();
    expect(screen.queryByText('Second thought')).not.toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'With hints' })).toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: 'On my own' })).not.toBeInTheDocument();
  });

  it('labels AI help, keeps working when it fails, and counts what it gave away', async () => {
    routes['GET /api/v1/questions/q1/attempts'] = { status: 200, body: [] };
    routes['GET /api/v1/ai/status'] = { status: 200, body: { available: true } };
    routes['GET /api/v1/questions/q1'] = {
      status: 200,
      body: {
        id: 'q1', status: 'ACTIVE',
        content: {
          title: 'Budget pair', statement: 'Find two items.', difficulty: 'EASY', topicIds: ['hashing'], pattern: 'Lookup',
          hints: [], estimatedMinutes: 20, sourceUrl: null, attribution: 'PrepPilot',
        },
      },
    };
    routes['POST /api/v1/ai/hint'] = {
      status: 503, body: { code: 'AI_UNAVAILABLE', message: 'AI help is not available right now. Everything else still works.' },
    };
    open('/questions/q1');
    expect(await screen.findByText(/they can be wrong/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Give me a hint' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Everything else still works');
    expect(screen.getByRole('radio', { name: 'On my own' })).toBeInTheDocument();

    routes['POST /api/v1/ai/hint'] = { status: 200, body: { text: 'What did you already see?' } };
    await userEvent.click(screen.getByRole('button', { name: 'Give me a hint' }));
    expect(await screen.findByText('What did you already see?')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: 'On my own' })).not.toBeInTheDocument();

    routes['POST /api/v1/ai/hint'] = { status: 200, body: { text: 'Keep a set.' } };
    await userEvent.click(screen.getByRole('button', { name: 'Show the full solution' }));
    expect(await screen.findByText('Keep a set.')).toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: 'With hints' })).not.toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'With the solution' })).toBeInTheDocument();
  });

  it('runs a timed test and asks before it ends with open questions', async () => {
    const item = { questionId: 'q1', title: 'Budget pair', statement: 'Find two.', difficulty: 'EASY', estimatedMinutes: 20, solved: null, elapsedSeconds: null };
    const test = {
      id: 't1', type: 'MIXED', topicName: null, status: 'OPEN', minutes: 45, startedAt: '2026-03-04T10:00:00Z', secondsLeft: 2700,
      items: [{ ...item, position: 1 }, { ...item, position: 2, questionId: 'q2', title: 'Zero sum' }],
    };
    const answered = { ...test, items: [{ ...test.items[0], solved: true, elapsedSeconds: 60 }, test.items[1]] };
    routes['GET /api/v1/assessments/t1'] = { status: 200, body: test };
    routes['PUT /api/v1/assessments/t1/answers/1'] = { status: 200, body: answered };
    routes['POST /api/v1/assessments/t1/submit'] = { status: 200, body: { ...answered, status: 'SUBMITTED', secondsLeft: 0 } };
    routes['GET /api/v1/assessments/t1/result'] = {
      status: 200,
      body: {
        solved: 1, answered: 1, questions: 2, elapsedSeconds: 60, byTopic: [{ name: 'Hashing', solved: 1, questions: 2 }],
        byDifficulty: [{ difficulty: 'EASY', solved: 1, questions: 2 }],
      },
    };
    open('/tests/t1');
    expect(await screen.findByRole('timer')).toHaveTextContent('45:00');
    await userEvent.click(screen.getByRole('button', { name: 'Yes, solved' }));
    expect(await screen.findByRole('heading', { name: 'Zero sum' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Question 1, solved' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Finish the test' }));
    expect(screen.getByText(/One question has no answer yet/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Finish anyway' }));
    expect(await screen.findByText('Hashing')).toBeInTheDocument();
    expect(screen.getByText('Not answered')).toBeInTheDocument();
  });

  it('asks for recall only on revisions that are due', async () => {
    const review = {
      id: 'r1', questionId: 'q1', questionTitle: 'Budget pair', difficulty: 'EASY', reviewMinutes: 8, dueOn: '2026-03-03',
      result: null, closedAt: null,
    };
    routes['GET /api/v1/revision/due'] = {
      status: 200,
      body: { today: '2026-03-04', items: [review, { ...review, id: 'r2', questionTitle: 'Zero sum', dueOn: '2026-03-09' }] },
    };
    routes['GET /api/v1/revision/history'] = { status: 200, body: [] };
    open('/revision');
    expect(await screen.findByRole('heading', { name: 'Coming up' })).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Good' })).toHaveLength(1);
  });

  it('marks an estimate from little evidence as an early guess', async () => {
    const counts = { attempts: 1, independent: 1, withHints: 0, withSolution: 0, unsolved: 0 };
    routes['GET /api/v1/analytics/overview'] = {
      status: 200,
      body: {
        questions: 1, counts, independentRate: 1, hintRate: 0, byDifficulty: [{ difficulty: 'EASY', counts }],
        medianMinutes: null, timedAttempts: 0, timedMinutes: 0, estimatedMinutes: 0,
        tasks: { total: 0, done: 0, skipped: 0, missed: 0 }, revision: { dueToday: 0, overdue: 0, done: 0 },
        mistakes: [{ mistake: 'EDGE_CASE', count: 2 }],
      },
    };
    routes['GET /api/v1/analytics/topics'] = {
      status: 200,
      body: {
        topics: [{
          topicId: 'hashing', name: 'Hashing', questionsTried: 1, questionsInTopic: 5,
          mastery: { score: 60, confidence: 'PROVISIONAL', sampleSize: 1 },
        }],
      },
    };
    routes['GET /api/v1/analytics/trends'] = {
      status: 200, body: { weeks: [{ from: '2026-03-02', counts, tasksDone: 0, tasksMissed: 0 }], days: [{ date: '2026-03-04', attempts: 1, solved: 1 }] },
    };
    routes['GET /api/v1/analytics/trends?topic=hashing'] = {
      status: 200,
      body: { weeks: [], mastery: [{ at: '2026-03-02T08:00:00Z', score: 20 }, { at: '2026-03-02T09:00:00Z', score: 40 }, { at: '2026-03-05T09:00:00Z', score: 60 }] },
    };
    open('/progress');
    expect(await screen.findByText(/early guess, 1 of 5 tried/)).toBeInTheDocument();
    expect(await screen.findByRole('img', { name: /1 on my own, 0 with help, 0 not solved/ })).toBeInTheDocument();
    expect(screen.getByText('Missed an edge case')).toBeInTheDocument();
    expect(screen.getByRole('row', { name: 'Wed, 4 March 2026 1 1', hidden: true })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Over time, Hashing' }));
    expect(await screen.findByRole('img', { name: 'Score from 40 on 2 Mar to 60 on 5 Mar' })).toBeInTheDocument();
  });

  it('shows an earlier version without letting it change', async () => {
    const current = { ...version, number: 2, createdAt: '2026-03-04T06:00:00Z' };
    routes['GET /api/v1/plans/active'] = { status: 200, body: { ...plan, version: current } };
    routes['GET /api/v1/plans/p1/tasks'] = { status: 200, body: [task] };
    routes['GET /api/v1/plans/p1/versions'] = { status: 200, body: [current, { ...version, createdAt: '2026-03-02T06:00:00Z' }] };
    routes['GET /api/v1/plans/p1/tasks?version=1'] = { status: 200, body: [{ ...task, questionTitle: 'Zero sum' }] };
    open('/plan');
    await userEvent.click(await screen.findByRole('link', { name: 'Version 1' }));
    expect(await screen.findByRole('link', { name: 'Zero sum' })).toBeInTheDocument();
    expect(screen.getByText('20 min, not done')).toBeInTheDocument();
    expect(screen.getByText(/You used it until Wed, 4 March 2026/)).toBeInTheDocument();
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();
  });

  it('previews an update and says when it went out of date', async () => {
    routes['GET /api/v1/plans/active'] = { status: 200, body: plan };
    routes['POST /api/v1/plans/p1/replan/preview'] = {
      status: 200,
      body: {
        id: 'u1', trigger: 'MISSED_TASKS', feasibility: 'FEASIBLE', findings: [], decidedAt: null,
        summary: {
          kept: 3, moved: 1, added: 0, removed: 0, missed: 1, deadlineBefore: null, deadline: '2026-03-20',
          weekMinutesBefore: null, weekMinutes: 600, weakerTopics: [], strongerTopics: [],
        },
        changes: [{
          kind: 'MOVED', type: 'PRACTICE', topicName: 'Hashing', questionTitle: 'Zero sum', from: '2026-03-03',
          to: '2026-03-05', minutes: 20, reason: 'MISSED',
        }],
      },
    };
    routes['POST /api/v1/plans/p1/replan/accept'] = {
      status: 409, body: { code: 'PREVIEW_OUTDATED', message: 'Something changed since this preview.' },
    };
    open('/plan/update');
    expect(await screen.findByText('its day has passed')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Use this plan' }));
    expect(await screen.findByRole('button', { name: 'Make a new preview' })).toBeInTheDocument();
  });
});

describe('admin', () => {
  const topics = [
    { id: 'hashing', name: 'Hashing', description: 'Maps.', learnMinutes: 60, prerequisites: [], parentId: null, position: 1, active: true },
    { id: 'graphs', name: 'Graphs', description: 'Nodes.', learnMinutes: 90, prerequisites: ['hashing'], parentId: null, position: 2, active: false },
  ];
  const question = {
    id: 'zero-sum', status: 'DRAFT', contentVersion: 4,
    content: {
      title: 'Zero sum', statement: 'Find it.', difficulty: 'EASY', topicIds: ['hashing', 'graphs'], pattern: 'Counting',
      hints: ['Count.', 'Add.'], estimatedMinutes: 20, reviewMinutes: 5, sourceType: 'ORIGINAL', sourceUrl: null,
      attribution: 'PrepPilot', licence: 'Own work', verifiedOn: '2026-01-01',
      priority: 'SHOULD', inputLimits: 'Up to 1000', editorialUrl: null, prerequisiteQuestionId: null,
    },
  };
  const sent = (method: string, path: string) => {
    const call = fetchMock.mock.calls.find(([url, init]) => url === `/api/v1${path}` && init.method === method);
    return call && (JSON.parse(String(call[1].body)) as unknown);
  };

  beforeEach(() => {
    routes['GET /api/v1/me'] = { status: 200, body: { ...ACCOUNT, role: 'ADMIN' } };
    routes['GET /api/v1/admin/topics'] = { status: 200, body: topics };
    routes['GET /api/v1/admin/questions/zero-sum'] = { status: 200, body: question };
    routes['GET /api/v1/admin/questions?'] = { status: 200, body: { items: [], page: 0, totalItems: 0, totalPages: 0 } };
  });

  it('is closed to candidates', async () => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    open('/admin/questions');
    expect(await screen.findByRole('heading', { name: 'This page doesn’t exist' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Admin' })).not.toBeInTheDocument();
  });

  it('changes a question, sending the version it started from', async () => {
    routes['PUT /api/v1/admin/questions/zero-sum?version=4'] = { status: 200, body: question };
    open('/admin/questions/zero-sum');
    await userEvent.clear(await screen.findByLabelText('Hint 1'));
    await userEvent.click(screen.getByRole('radio', { name: /Live/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Save question' }));
    expect(await screen.findByText('Saved “Zero sum”.')).toBeInTheDocument();
    expect(sent('PUT', '/admin/questions/zero-sum?version=4')).toEqual({ ...question.content, hints: ['Add.'], status: 'ACTIVE' });
  });

  it('keeps what was typed when someone else changed the question', async () => {
    routes['PUT /api/v1/admin/questions/zero-sum?version=4'] = {
      status: 409, body: { code: 'EDITED_MEANWHILE', message: 'Someone else changed this question.' },
    };
    open('/admin/questions/zero-sum');
    await userEvent.type(await screen.findByLabelText('Title'), ' again');
    await userEvent.click(screen.getByRole('button', { name: 'Save question' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Someone else changed');
    expect(screen.getByLabelText('Title')).toHaveValue('Zero sum again');
  });

  it('adds a topic with an ID made from its name', async () => {
    routes['POST /api/v1/admin/topics'] = { status: 201, body: topics[0] };
    open('/admin/topics/new');
    await userEvent.type(await screen.findByLabelText('Name'), 'Bits & Bytes!');
    await userEvent.type(screen.getByLabelText('Description'), 'Binary.');
    await userEvent.click(screen.getByRole('checkbox', { name: 'Hashing' }));
    await userEvent.click(screen.getByRole('button', { name: 'Save topic' }));
    expect(await screen.findByText('Saved “Hashing”.')).toBeInTheDocument();
    expect(sent('POST', '/admin/topics')).toEqual({
      id: 'bits-bytes',
      topic: {
        name: 'Bits & Bytes!', description: 'Binary.', parentId: null, learnMinutes: 60, position: 3, active: true,
        prerequisites: ['hashing'],
      },
    });
  });

  it('lists changes and names no account', async () => {
    routes['GET /api/v1/admin/audit?page=0&size=50'] = {
      status: 200,
      body: { items: [{ at: '2026-03-04T10:00:00Z', action: 'ACCOUNT_DELETED', subject: 'u1', actorId: null }], page: 0, totalItems: 1, totalPages: 1 },
    };
    open('/admin/history');
    expect(await screen.findByRole('row', { name: /Account deleted u1 A deleted account/ })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Older' })).toBeDisabled();
  });

  it('explains what is wrong with an import', async () => {
    routes['POST /api/v1/admin/questions/import'] = {
      status: 400,
      body: { code: 'VALIDATION_FAILED', message: 'Check the highlighted fields.', fieldErrors: [{ field: 'questions[1].question.title', message: 'Enter a title.' }] },
    };
    open('/admin/import');
    const box = await screen.findByLabelText('Or paste the JSON');
    fireEvent.change(box, { target: { value: 'nonsense' } });
    await userEvent.click(screen.getByRole('button', { name: 'Add the questions' }));
    expect(screen.getByText(/This is not valid JSON/)).toBeInTheDocument();
    fireEvent.change(box, { target: { value: '[{}, {}]' } });
    await userEvent.click(screen.getByRole('button', { name: 'Add the questions' }));
    expect(await screen.findByText('Question 2, title: Enter a title.')).toBeInTheDocument();
  });
});

describe('describing a goal', () => {
  const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
  const week = (minutes: number) => Object.fromEntries(DAYS.map((day) => [day, minutes]));
  const topic = { parentId: null, description: '', learnMinutes: 40, position: 1, active: true, prerequisites: [] };
  const saved = (path: string) =>
    fetchMock.mock.calls.filter(([url, init]) => init.method === 'PUT' && url.endsWith(path)).map(([, init]) => JSON.parse(String(init.body)) as unknown);

  beforeEach(() => {
    routes['GET /api/v1/me'] = { status: 200, body: ACCOUNT };
    routes['GET /api/v1/ai/status'] = { status: 200, body: { available: true } };
    routes['GET /api/v1/me/profile'] = { status: 404, body: { code: 'PROFILE_NOT_SET', message: 'No goal is saved yet.' } };
    routes['GET /api/v1/me/availability'] = { status: 200, body: { minutes: week(0), exceptions: [] } };
    routes['GET /api/v1/me/topics'] = { status: 200, body: { ratings: { graphs: 'COMFORTABLE', hashing: 'COMPLETED' } } };
    routes['GET /api/v1/topics'] = { status: 200, body: [{ ...topic, id: 'graphs', name: 'Graphs' }, { ...topic, id: 'hashing', name: 'Hashing' }] };
    routes['PUT /api/v1/me/profile'] = { status: 200, body: {} };
    routes['PUT /api/v1/me/availability'] = { status: 200, body: {} };
    routes['PUT /api/v1/me/topics'] = { status: 200, body: {} };
  });

  it('fills in a draft, saves nothing before the candidate confirms, then saves all of it', async () => {
    routes['POST /api/v1/ai/goal'] = { status: 200, body: { targetDate: '2099-02-08', minutes: week(120), weakTopics: ['graphs'] } };
    open('/home');
    await userEvent.click(await screen.findByRole('link', { name: 'Describe your goal in a sentence' }));
    expect(await screen.findByText(/goes to an outside AI service/)).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Your goal'), 'Interview in 6 weeks');
    await userEvent.click(screen.getByRole('button', { name: 'Read my goal' }));

    expect(await screen.findByText(/Nothing is saved yet/)).toBeInTheDocument();
    expect(screen.getByLabelText('Interview date')).toHaveValue('2099-02-08');
    expect(screen.getByLabelText('Monday')).toHaveValue('120');
    expect(screen.getByRole('checkbox', { name: 'Graphs' })).toBeChecked();
    expect(screen.queryByText(/did not find/)).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init.method === 'PUT')).toBe(false);

    fireEvent.change(screen.getByLabelText('Sunday'), { target: { value: '0' } });
    await userEvent.type(screen.getByLabelText('Role you want'), 'SDE-1');
    await userEvent.type(screen.getByLabelText('Language you’ll solve in'), 'Java');
    await userEvent.click(screen.getByRole('button', { name: 'Save and see my roadmap' }));
    await vi.waitFor(() => expect(saved('/me/topics')).toEqual([{ ratings: { hashing: 'COMPLETED', graphs: 'WEAK' } }]));
    expect(saved('/me/profile')[0]).toMatchObject({ targetDate: '2099-02-08', targetRole: 'SDE-1', candidateType: 'FRESHER' });
    expect(saved('/me/availability')).toEqual([{ minutes: { ...week(120), SUNDAY: 0 } }]);
    await vi.waitFor(() => expect(screen.queryByRole('heading', { name: 'Describe your goal' })).not.toBeInTheDocument());
  });

  it('says what it did not find and needs some study time', async () => {
    routes['POST /api/v1/ai/goal'] = { status: 200, body: { targetDate: null, minutes: null, weakTopics: [] } };
    open('/setup/describe');
    await userEvent.type(await screen.findByLabelText('Your goal'), 'Help');
    await userEvent.click(screen.getByRole('button', { name: 'Read my goal' }));
    expect(await screen.findByText(/It did not find an interview date.*study hours.*weak topics/)).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Interview date'), { target: { value: '2099-01-01' } });
    await userEvent.type(screen.getByLabelText('Role you want'), 'SDE-1');
    await userEvent.type(screen.getByLabelText('Language you’ll solve in'), 'Java');
    await userEvent.click(screen.getByRole('button', { name: 'Save and see my roadmap' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('at least one day');
    expect(saved('/me/profile')).toEqual([]);
  });

  it('points to the form when the AI fails', async () => {
    routes['POST /api/v1/ai/goal'] = { status: 503, body: { code: 'AI_UNAVAILABLE', message: 'AI help is not available right now.' } };
    open('/setup/describe');
    await userEvent.type(await screen.findByLabelText('Your goal'), 'Help');
    await userEvent.click(screen.getByRole('button', { name: 'Read my goal' }));
    expect(await screen.findByRole('link', { name: 'fill in the form' })).toHaveAttribute('href', '/setup/goal');
  });

  it('is not offered when the AI is off', async () => {
    routes['GET /api/v1/ai/status'] = { status: 200, body: { available: false } };
    open('/home');
    expect(await screen.findByRole('link', { name: 'Set your goal' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Describe your goal/ })).not.toBeInTheDocument();
  });
});
