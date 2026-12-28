import { useMutation, useQueryClient } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api, fieldError } from '../api/client';
import { Choice } from '../components/Choice';
import { Field, TextArea } from '../components/Field';
import { Loaded } from '../components/Loaded';
import { usePlan } from '../plan/plan';
import { type GoalDraft, useAiGoal, useAiStatus } from '../questions/ai';
import { type Topic, useTopics } from '../questions/catalog';
import {
  DAYS, type Profile, type Ratings, useAvailability, useProfile, useRatings, type Week,
} from './candidate';
import { today } from './format';
import { WeekInputs } from './WeekInputs';

const EXAMPLE = 'Interview in 6 weeks. 2 hours on weekdays, 4 on Saturday. Weak in graphs and dynamic programming.';

interface Confirmed {
  profile: Profile;
  week: Week;
  ratings: Ratings;
}

/** Saves through the same requests as the setup pages. Each one replaces what it saves, so a second try is safe. */
function useSaveAll() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async ({ profile, week, ratings }: Confirmed) => {
      await api('PUT', '/me/profile', profile);
      await api('PUT', '/me/availability', { minutes: week });
      await api('PUT', '/me/topics', { ratings });
    },
    onSettled: () => client.invalidateQueries(),
  });
}

interface ConfirmProps {
  draft: GoalDraft;
  profile: Profile | null;
  savedWeek: Week;
  ratings: Ratings;
  topics: Topic[];
}

function Confirm({ draft, profile, savedWeek, ratings, topics }: ConfirmProps) {
  const [week, setWeek] = useState(draft.minutes ?? savedWeek);
  const [weak, setWeak] = useState(
    () => new Set([...draft.weakTopics, ...Object.keys(ratings).filter((id) => ratings[id] === 'WEAK')]),
  );
  const [noHours, setNoHours] = useState(false);
  const save = useSaveAll();
  const plan = usePlan();
  const navigate = useNavigate();
  const missing = [
    !draft.targetDate && 'an interview date between today and two years from now',
    !draft.minutes && 'your study hours for each day',
    !draft.weakTopics.length && 'any weak topics',
  ].filter(Boolean);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const empty = DAYS.every((day) => week[day] === 0);
    setNoHours(empty);
    if (empty) return;
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name) ?? '').trim();
    const targetDate = text('targetDate');
    const others = Object.entries(ratings).filter(([id, rating]) => rating !== 'WEAK' && !weak.has(id));
    save.mutate(
      {
        profile: {
          candidateType: 'FRESHER', experienceYears: 0, targetCompany: null, interviewedBefore: false,
          timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
          ...profile,
          startDate: profile && profile.startDate <= targetDate ? profile.startDate : today(),
          targetRole: text('targetRole'),
          language: text('language'),
          selfRatedLevel: text('selfRatedLevel') as Profile['selfRatedLevel'],
          targetDate,
        },
        week,
        ratings: Object.fromEntries([...others, ...[...weak].map((id) => [id, 'WEAK'] as const)]),
      },
      { onSuccess: () => void navigate(plan.data ? '/plan/update' : '/plan/new') },
    );
  }

  return (
    <form className="setup" onSubmit={submit}>
      <div role="status">
        <h2>Is this right?</h2>
        <p>An AI filled this in from your text and can be wrong. Nothing is saved yet, so change what does not fit.</p>
        {missing.length > 0 && <p>It did not find {missing.join(', or ')}.</p>}
      </div>
      <Field
        id="targetDate" label="Interview date" type="date" required min={today()}
        defaultValue={draft.targetDate ?? profile?.targetDate} error={fieldError(save.error, 'targetDate')}
      />
      <fieldset className="plain">
        <legend>Study time</legend>
        <WeekInputs week={week} onChange={setWeek} />
      </fieldset>
      <fieldset className="checks">
        <legend>Weak topics</legend>
        <p>These get more practice.</p>
        <div>
          {topics.map((topic) => (
            <label key={topic.id}>
              <input
                type="checkbox" checked={weak.has(topic.id)}
                onChange={() => {
                  const next = new Set(weak);
                  if (!next.delete(topic.id)) next.add(topic.id);
                  setWeak(next);
                }}
              />
              {topic.name}
            </label>
          ))}
        </div>
      </fieldset>
      <Choice
        name="selfRatedLevel" legend="How comfortable are you with DSA overall?" value={profile?.selfRatedLevel ?? 'BEGINNER'}
        options={[
          { value: 'BEGINNER', label: 'Beginner', note: 'Still learning the basics' },
          { value: 'INTERMEDIATE', label: 'Intermediate', note: 'Easy problems are fine, medium ones take help' },
          { value: 'ADVANCED', label: 'Advanced', note: 'I solve most medium problems alone' },
        ]}
      />
      <div className="pair">
        <Field
          id="targetRole" label="Role you want" maxLength={60} required defaultValue={profile?.targetRole}
          hint="Saved with your goal. It does not change the plan." error={fieldError(save.error, 'targetRole')}
        />
        <Field
          id="language" label="Language you’ll solve in" maxLength={30} required defaultValue={profile?.language}
          error={fieldError(save.error, 'language')}
        />
      </div>
      {noHours && <p className="alert" role="alert">Set study time for at least one day.</p>}
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save and see my roadmap'}</button>
    </form>
  );
}

function Describe() {
  const read = useAiGoal();
  const [text, setText] = useState('');
  const profile = useProfile();
  const availability = useAvailability();
  const ratings = useRatings();
  const topics = useTopics();
  return (
    <>
      <form
        className="setup"
        onSubmit={(event) => {
          event.preventDefault();
          read.mutate({ text: text.trim(), today: today() });
        }}
      >
        <TextArea
          id="goal-text" label="Your goal" rows={3} maxLength={500} required value={text} placeholder={EXAMPLE}
          onChange={(event) => setText(event.target.value)}
          hint="This text goes to an outside AI service, which reads the date, hours and weak topics from it. Leave out anything private."
        />
        <button className="button" disabled={read.isPending || !text.trim()}>{read.isPending ? 'Reading…' : 'Read my goal'}</button>
        {read.isPending && <p role="status">This can take half a minute.</p>}
        {read.error && <p className="alert" role="alert">{read.error.message} You can <Link to="/setup/goal">fill in the form</Link> instead.</p>}
      </form>
      {read.data && (
        <Loaded query={profile}>
          {(savedProfile) => (
            <Loaded query={availability}>
              {(hours) => (
                <Loaded query={ratings}>
                  {(savedRatings) => (
                    <Loaded query={topics}>
                      {(list) => (
                        <Confirm
                          key={read.submittedAt} draft={read.data} profile={savedProfile} savedWeek={hours.minutes}
                          ratings={savedRatings} topics={list}
                        />
                      )}
                    </Loaded>
                  )}
                </Loaded>
              )}
            </Loaded>
          )}
        </Loaded>
      )}
    </>
  );
}

export function DescribePage() {
  const status = useAiStatus();
  return (
    <>
      <h1>Describe your goal</h1>
      <p className="lead">Write it in your own words. You check what was understood, then the planner builds your roadmap.</p>
      <Loaded query={status}>
        {({ available }) =>
          available ? <Describe /> : <p>AI help is not switched on here. <Link to="/setup/goal">Fill in the form</Link> instead.</p>
        }
      </Loaded>
    </>
  );
}
