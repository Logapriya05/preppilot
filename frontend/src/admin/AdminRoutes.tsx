import { Navigate, NavLink, Outlet, Route, Routes, useLocation } from 'react-router-dom';
import { HistoryPage } from './HistoryPage';
import { ImportPage } from './ImportPage';
import { QuestionEditorPage } from './QuestionEditorPage';
import { QuestionListPage } from './QuestionListPage';
import { TopicEditorPage } from './TopicEditorPage';
import { TopicListPage } from './TopicListPage';

function AdminLayout() {
  const { state } = useLocation() as { state: { saved?: string } | null };
  return (
    <>
      <nav className="tabs" aria-label="Admin">
        <NavLink to="/admin/questions">Questions</NavLink>
        <NavLink to="/admin/topics">Topics</NavLink>
        <NavLink to="/admin/import">Import</NavLink>
        <NavLink to="/admin/history">History</NavLink>
      </nav>
      {state?.saved && <p className="saved" role="status">{state.saved}</p>}
      <Outlet />
    </>
  );
}

export default function AdminRoutes() {
  return (
    <Routes>
      <Route element={<AdminLayout />}>
        <Route index element={<Navigate to="questions" replace />} />
        <Route path="questions" element={<QuestionListPage />} />
        <Route path="questions/new" element={<QuestionEditorPage />} />
        <Route path="questions/:id" element={<QuestionEditorPage />} />
        <Route path="topics" element={<TopicListPage />} />
        <Route path="topics/new" element={<TopicEditorPage />} />
        <Route path="topics/:id" element={<TopicEditorPage />} />
        <Route path="import" element={<ImportPage />} />
        <Route path="history" element={<HistoryPage />} />
        <Route path="*" element={<Navigate to="/admin/questions" replace />} />
      </Route>
    </Routes>
  );
}
