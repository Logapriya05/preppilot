interface Props<T extends string> {
  question: string;
  options: { value: T; label: string }[];
  disabled: boolean;
  onAnswer: (value: T) => void;
}

/** One question answered with a single press. */
export function Answers<T extends string>({ question, options, disabled, onAnswer }: Props<T>) {
  return (
    <div className="answers" role="group" aria-label={question}>
      <b>{question}</b>
      {options.map((option) => (
        <button key={option.value} type="button" disabled={disabled} onClick={() => onAnswer(option.value)}>
          {option.label}
        </button>
      ))}
    </div>
  );
}
