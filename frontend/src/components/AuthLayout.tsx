import type { ReactNode } from 'react';
import { Logo } from './Logo';
import { Plane, Star } from './Plane';

export function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="auth">
      <main>
        <Logo />
        <h1>{title}</h1>
        {children}
      </main>
      <aside aria-hidden="true">
        <svg viewBox="0 0 500 520" preserveAspectRatio="xMidYMax slice">
          {[70, 125, 185, 250].map((height, i) => (
            <rect key={height} x={60 + i * 98} y={520 - height} width={76} height={height + 10} rx={9} fill="var(--sage)" />
          ))}
          <path d="M-20 400C80 370 180 300 245 205" fill="none" stroke="var(--cream)" strokeWidth={6} strokeLinecap="round" />
          <Plane x={215} y={90} size={140} />
          <Star x={385} y={55} size={44} />
        </svg>
      </aside>
    </div>
  );
}
