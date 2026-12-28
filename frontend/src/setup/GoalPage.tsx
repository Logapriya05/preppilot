import { type FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { fieldError } from '../api/client';
import { Choice } from '../components/Choice';
import { Field } from '../components/Field';
import { Loaded } from '../components/Loaded';
import { useAiStatus } from '../questions/ai';
import { type Profile, useProfile, useSaveProfile } from './candidate';
import { today } from './format';

const LANGUAGES = ['Java', 'Python', 'C++', 'JavaScript', 'TypeScript', 'C#', 'C', 'Go', 'Kotlin', 'Rust', 'Swift'];
const ROLES = ['SDE-1', 'SDE-2', 'Senior software engineer', 'Backend engineer', 'Frontend engineer', 'Full-stack engineer'];

function GoalForm({ saved }: { saved: Profile | null }) {
  const save = useSaveProfile();
  const navigate = useNavigate();
  const [type, setType] = useState<string>(saved?.candidateType ?? 'FRESHER');
  const zone = saved?.timezone ?? Intl.DateTimeFormat().resolvedOptions().timeZone;
  const zones = [...new Set([zone, ...Intl.supportedValuesOf('timeZone')])].sort();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name) ?? '').trim();
    const goal: Profile = {
      candidateType: type as Profile['candidateType'],
      experienceYears: type === 'FRESHER' ? 0 : Number(text('experienceYears')),
      targetRole: text('targetRole'),
      targetCompany: text('targetCompany') || null,
      language: text('language'),
      selfRatedLevel: text('selfRatedLevel') as Profile['selfRatedLevel'],
      interviewedBefore: text('interviewedBefore') === 'yes',
      startDate: text('startDate'),
      targetDate: text('targetDate'),
      timezone: text('timezone'),
    };
    save.mutate(goal, { onSuccess: () => void navigate('/setup/hours') });
  }

  return (
    <form className="setup" onSubmit={submit}>
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <Choice
        name="candidateType" legend="Where are you now?" value={type} onChange={setType}
        options={[
          { value: 'FRESHER', label: 'Fresher', note: 'Preparing for a first job' },
          { value: 'EXPERIENCED', label: 'Experienced', note: 'Already working as a developer' },
        ]}
      />
      {type === 'EXPERIENCED' && (
        <Field
          id="experienceYears" label="Years of experience" type="number" min={0} max={50} required
          defaultValue={saved?.experienceYears ?? 1} error={fieldError(save.error, 'experienceYears')}
        />
      )}
      <div className="pair">
        <Field id="targetRole" label="Role you want" list="roles" maxLength={60} required defaultValue={saved?.targetRole} error={fieldError(save.error, 'targetRole')} />
        <Field id="targetCompany" label="Company (optional)" maxLength={80} defaultValue={saved?.targetCompany ?? ''} error={fieldError(save.error, 'targetCompany')} />
      </div>
      <Field id="language" label="Language you’ll solve in" list="languages" maxLength={30} required defaultValue={saved?.language} error={fieldError(save.error, 'language')} />
      <datalist id="roles">{ROLES.map((role) => <option key={role} value={role} />)}</datalist>
      <datalist id="languages">{LANGUAGES.map((language) => <option key={language} value={language} />)}</datalist>
      <Choice
        name="selfRatedLevel" legend="How comfortable are you with DSA?" value={saved?.selfRatedLevel ?? 'BEGINNER'}
        options={[
          { value: 'BEGINNER', label: 'Beginner', note: 'Still learning the basics' },
          { value: 'INTERMEDIATE', label: 'Intermediate', note: 'Easy problems are fine, medium ones take help' },
          { value: 'ADVANCED', label: 'Advanced', note: 'I solve most medium problems alone' },
        ]}
      />
      <Choice
        name="interviewedBefore" legend="Have you done a coding interview before?" value={saved?.interviewedBefore ? 'yes' : 'no'}
        options={[{ value: 'no', label: 'Not yet' }, { value: 'yes', label: 'Yes' }]}
      />
      <div className="pair">
        <Field id="startDate" label="Start on" type="date" required defaultValue={saved?.startDate ?? today()} error={fieldError(save.error, 'startDate')} />
        <Field id="targetDate" label="Interview date" type="date" required min={today()} defaultValue={saved?.targetDate} error={fieldError(save.error, 'targetDate')} />
      </div>
      <div className="field">
        <label htmlFor="timezone">Time zone</label>
        <select id="timezone" name="timezone" defaultValue={zone}>
          {zones.map((name) => <option key={name} value={name}>{name.replaceAll('_', ' ')}</option>)}
        </select>
      </div>
      <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save and set hours'}</button>
    </form>
  );
}

export function GoalPage() {
  const profile = useProfile();
  const ai = useAiStatus();
  return (
    <>
      <h1>What are you preparing for?</h1>
      {ai.data?.available && (
        <p className="hint-line">In a hurry? <Link to="/setup/describe">Describe your goal in a sentence</Link> instead.</p>
      )}
      <Loaded query={profile}>{(saved) => <GoalForm saved={saved} />}</Loaded>
    </>
  );
}
