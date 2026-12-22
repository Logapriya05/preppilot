import { useState } from 'react';
import { Field } from '../components/Field';
import { entryError } from './admin';

interface Props {
  name: 'title' | 'name';
  label: string;
  maxLength: number;
  maxIdLength: number;
  error: Error | null;
}

/** The name of a new entry, and an ID made from it that the editor can still change. */
export function NameAndId({ name, label, maxLength, maxIdLength, error }: Props) {
  const [text, setText] = useState('');
  const [ownId, setOwnId] = useState<string>();
  const madeId = text.toLowerCase().replace(/[^a-z0-9]+/g, '-').slice(0, maxIdLength).replace(/^-|-$/g, '');
  return (
    <div className="pair">
      <Field id={name} label={label} required maxLength={maxLength} value={text} onChange={(e) => setText(e.target.value)} error={entryError(error, name)} />
      <Field
        id="id" label="ID" required maxLength={maxIdLength} pattern="[a-z0-9]+(-[a-z0-9]+)*" value={ownId ?? madeId}
        title="Lower-case words joined by hyphens" onChange={(e) => setOwnId(e.target.value)} error={entryError(error, 'id')}
        hint="Used in the page address. It can’t be changed later."
      />
    </div>
  );
}
