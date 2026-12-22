import { NavLink, Outlet } from 'react-router-dom';

export function SetupLayout() {
  return (
    <>
      <nav className="tabs" aria-label="Setup">
        <NavLink to="/setup/goal">Goal</NavLink>
        <NavLink to="/setup/hours">Hours</NavLink>
        <NavLink to="/setup/preferences">Preferences</NavLink>
        <NavLink to="/setup/topics">Topics</NavLink>
      </nav>
      <Outlet />
    </>
  );
}
