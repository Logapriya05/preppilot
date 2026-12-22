interface Props {
  name: string;
  legend: string;
  value: string;
  options: { value: string; label: string; note?: string }[];
  onChange?: (value: string) => void;
}

/** A group of radio buttons shown as selectable tiles. */
export function Choice({ name, legend, value, options, onChange }: Props) {
  return (
    <fieldset className="choice">
      <legend>{legend}</legend>
      <div>
        {options.map((option) => (
          <label key={option.value}>
            <input
              type="radio" name={name} value={option.value} defaultChecked={option.value === value}
              onChange={() => onChange?.(option.value)}
            />
            <span>
              <b>{option.label}</b>
              {option.note && <small>{option.note}</small>}
            </span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
