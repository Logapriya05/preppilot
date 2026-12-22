import { Plane, Star } from './Plane';

const DONE = [84, 104, 98, 128];
const AHEAD = [150, 168, 160, 190, 214, 236];
const BASE = 500;
const STEP = 62;
const bar = (index: number) => 14 + index * STEP;

/** Days as the logo's bars, with the plane re-routing after a missed one. */
export function CoursePicture() {
  return (
    <svg className="course" viewBox="0 0 700 500" role="img" aria-labelledby="course-title">
      <title id="course-title">
        A study plan drawn as daily bars. After a missed day the flight path bends to a new course that still
        reaches interview day.
      </title>
      {DONE.map((height, i) => (
        <rect key={i} x={bar(i)} y={BASE - height} width={46} height={height + 8} rx={6} fill="var(--teal)" />
      ))}
      <rect
        x={bar(4)} y={BASE - 134} width={46} height={150} rx={6}
        fill="none" stroke="var(--rust)" strokeWidth={3} strokeDasharray="8 7"
      />
      {AHEAD.map((height, i) => (
        <rect key={i} x={bar(i + 5)} y={BASE - height} width={46} height={height + 8} rx={6} fill="var(--sage)" />
      ))}
      <path d="M10 368C100 330 190 306 285 296" fill="none" stroke="var(--teal)" strokeWidth={5} strokeLinecap="round" />
      <path
        d="M285 296C400 282 530 262 690 226" fill="none"
        stroke="var(--teal)" strokeOpacity={0.45} strokeWidth={3} strokeDasharray="3 10" strokeLinecap="round"
      />
      <path d="M285 296C350 288 410 240 470 172" fill="none" stroke="var(--rust)" strokeWidth={6} strokeLinecap="round" />
      <circle cx={285} cy={296} r={9} fill="var(--white)" stroke="var(--rust)" strokeWidth={5} />
      <Plane x={446} y={78} size={132} />
      <Star x={622} y={14} size={54} />
      <g className="course-label">
        <text x={277} y={336} textAnchor="middle">Missed day</text>
        <text x={394} y={208} textAnchor="end">New course</text>
        <text x={606} y={48} textAnchor="end">Interview day</text>
      </g>
    </svg>
  );
}
