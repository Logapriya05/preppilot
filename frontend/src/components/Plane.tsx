/** The paper plane from the logo, nose at the top right. Drawn in a 100 by 84 box. */
export function Plane({ x, y, size = 100 }: { x: number; y: number; size?: number }) {
  return (
    <g transform={`translate(${x} ${y}) scale(${size / 100})`}>
      <path d="M100 0 0 39l38 7z" fill="var(--rust)" />
      <path d="M100 0 38 46l22 38z" fill="var(--rust)" />
      <path d="M100 0 38 46l12 21 10-20z" fill="var(--rust-deep)" />
    </g>
  );
}

export function Star({ x, y, size = 40 }: { x: number; y: number; size?: number }) {
  return (
    <path
      transform={`translate(${x} ${y}) scale(${size / 40})`}
      d="M20 0c2 13 7 18 20 20-13 2-18 7-20 20C18 27 13 22 0 20 13 18 18 13 20 0z"
      fill="var(--rust)"
    />
  );
}
