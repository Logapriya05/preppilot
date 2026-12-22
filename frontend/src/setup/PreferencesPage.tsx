import type { FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { fieldError } from '../api/client';
import { Choice } from '../components/Choice';
import { Field } from '../components/Field';
import { Loaded } from '../components/Loaded';
import { type Preferences, usePreferences, useSavePreferences } from './candidate';

function PreferencesForm({ saved }: { saved: Preferences }) {
  const save = useSavePreferences();
  const navigate = useNavigate();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const preferences: Preferences = {
      difficultyPolicy: form.get('difficultyPolicy') as Preferences['difficultyPolicy'],
      revisionPolicy: form.get('revisionPolicy') as Preferences['revisionPolicy'],
      includeAssessments: form.get('includeAssessments') === 'yes',
      dailyQuestionTarget: Number(form.get('dailyQuestionTarget')),
      maxHardPerDay: Number(form.get('maxHardPerDay')),
      breakMinutesPerHour: Number(form.get('breakMinutesPerHour')),
    };
    save.mutate(preferences, { onSuccess: () => void navigate('/setup/topics') });
  }

  return (
    <form className="setup" onSubmit={submit}>
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <div className="pair">
        <Field id="dailyQuestionTarget" label="New questions a day, at most" type="number" min={1} max={20} required defaultValue={saved.dailyQuestionTarget} error={fieldError(save.error, 'dailyQuestionTarget')} />
        <Field id="maxHardPerDay" label="Hard questions a day, at most" type="number" min={0} max={20} required defaultValue={saved.maxHardPerDay} error={fieldError(save.error, 'maxHardPerDay')} />
      </div>
      <Choice
        name="difficultyPolicy" legend="How fast should it get harder?" value={saved.difficultyPolicy}
        options={[
          { value: 'GENTLE', label: 'Gently', note: 'Stay longer on easy problems' },
          { value: 'BALANCED', label: 'Steadily', note: 'Move up as you solve on your own' },
          { value: 'STRETCH', label: 'Quickly', note: 'Reach medium and hard problems early' },
        ]}
      />
      <Choice
        name="revisionPolicy" legend="How often should old problems come back?" value={saved.revisionPolicy}
        options={[
          { value: 'LIGHT', label: 'Rarely', note: 'More time for new problems' },
          { value: 'STANDARD', label: 'Regularly', note: 'A mix of both' },
          { value: 'FREQUENT', label: 'Often', note: 'Remember more, cover less' },
        ]}
      />
      <Field
        id="breakMinutesPerHour" label="Minutes of break in every study hour" type="number" min={0} max={20} required
        defaultValue={saved.breakMinutesPerHour} hint="Your plan leaves this time free." error={fieldError(save.error, 'breakMinutesPerHour')}
      />
      <Choice
        name="includeAssessments" legend="Include timed tests?" value={saved.includeAssessments ? 'yes' : 'no'}
        options={[{ value: 'yes', label: 'Yes' }, { value: 'no', label: 'No' }]}
      />
      <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save and rate topics'}</button>
    </form>
  );
}

export function PreferencesPage() {
  const preferences = usePreferences();
  return (
    <>
      <h1>How do you like to practise?</h1>
      <Loaded query={preferences}>{(saved) => <PreferencesForm saved={saved} />}</Loaded>
    </>
  );
}
