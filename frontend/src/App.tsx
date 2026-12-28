import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { GuestOnly, RequireAccount, RequireAdmin } from './auth/guards';
import { AppLayout } from './components/AppLayout';
import { AccountPage } from './pages/AccountPage';
import { ForgotPassword } from './pages/ForgotPassword';
import { Home } from './pages/Home';
import { Landing } from './pages/Landing';
import { Login } from './pages/Login';
import { NotFound } from './pages/NotFound';
import { Register } from './pages/Register';
import { ResetPassword } from './pages/ResetPassword';
import { NewPlanPage } from './plan/NewPlanPage';
import { PlanPage } from './plan/PlanPage';
import { UpdatePlanPage } from './plan/UpdatePlanPage';
import { VersionPage } from './plan/VersionPage';
import { ProgressPage } from './progress/ProgressPage';
import { QuestionPage } from './questions/QuestionPage';
import { QuestionsPage } from './questions/QuestionsPage';
import { RevisionPage } from './revision/RevisionPage';
import { DescribePage } from './setup/DescribePage';
import { GoalPage } from './setup/GoalPage';
import { HoursPage } from './setup/HoursPage';
import { PreferencesPage } from './setup/PreferencesPage';
import { SetupLayout } from './setup/SetupLayout';
import { TopicsPage } from './setup/TopicsPage';
import { TestPage } from './tests/TestPage';
import { TestsPage } from './tests/TestsPage';

/** Loaded on demand, because few people are admins. */
const AdminRoutes = lazy(() => import('./admin/AdminRoutes'));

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
          <Route path="/plan" element={<PlanPage />} />
          <Route path="/plan/new" element={<NewPlanPage />} />
          <Route path="/questions" element={<QuestionsPage />} />
          <Route path="/questions/:id" element={<QuestionPage />} />
          <Route path="/plan/update" element={<UpdatePlanPage />} />
          <Route path="/plan/versions/:number" element={<VersionPage />} />
          <Route path="/revision" element={<RevisionPage />} />
          <Route path="/tests" element={<TestsPage />} />
          <Route path="/tests/:id" element={<TestPage />} />
          <Route path="/progress" element={<ProgressPage />} />
          <Route path="/account" element={<AccountPage />} />
          <Route path="/setup" element={<SetupLayout />}>
            <Route index element={<Navigate to="goal" replace />} />
            <Route path="describe" element={<DescribePage />} />
            <Route path="goal" element={<GoalPage />} />
            <Route path="hours" element={<HoursPage />} />
            <Route path="preferences" element={<PreferencesPage />} />
            <Route path="topics" element={<TopicsPage />} />
          </Route>
        </Route>
        <Route element={<RequireAdmin />}>
          <Route element={<AppLayout />}>
            <Route path="/admin/*" element={<Suspense fallback={<p role="status">Loading…</p>}><AdminRoutes /></Suspense>} />
          </Route>
        </Route>
      </Route>
      <Route path="*" element={<NotFound />} />
    </Routes>
  );
}
