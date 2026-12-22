import { Link } from 'react-router-dom';
import logo from '../assets/logo.png';

export function Logo({ to = '/' }: { to?: string }) {
  return (
    <Link to={to} className="logo">
      <img src={logo} alt="PrepPilot home" width={702} height={202} />
    </Link>
  );
}
