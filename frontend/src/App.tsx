import { Navigate, Route, Routes } from 'react-router-dom';
import { GuestOnly, RequireAccount } from './auth/guards';
import { AppLayout } from './components/AppLayout';
import { AccountPage } from './pages/AccountPage';
import { ForgotPassword } from './pages/ForgotPassword';
import { Home } from './pages/Home';
import { Landing } from './pages/Landing';
import { Login } from './pages/Login';
import { NotFound } from './pages/NotFound';
import { Register } from './pages/Register';
import { ResetPassword } from './pages/ResetPassword';
import { GoalPage } from './setup/GoalPage';
import { HoursPage } from './setup/HoursPage';
import { PreferencesPage } from './setup/PreferencesPage';
import { SetupLayout } from './setup/SetupLayout';

export function App() {
  return (
    <Routes>
      <Route path="/" element={<Landing />} />
      <Route path="/reset-password" element={<ResetPassword />} />
      <Route element={<GuestOnly />}>
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
      </Route>
      <Route element={<RequireAccount />}>
        <Route element={<AppLayout />}>
          <Route path="/home" element={<Home />} />
          <Route path="/account" element={<AccountPage />} />
          <Route path="/setup" element={<SetupLayout />}>
            <Route index element={<Navigate to="goal" replace />} />
            <Route path="goal" element={<GoalPage />} />
            <Route path="hours" element={<HoursPage />} />
            <Route path="preferences" element={<PreferencesPage />} />
          </Route>
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
