import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShellLayout } from '../components/AppShellLayout'
import { GuestRoute } from '../components/GuestRoute'
import { ProtectedRoute } from '../components/ProtectedRoute'
import { LoginPage } from '../pages/LoginPage'
import { RegisterPage } from '../pages/RegisterPage'
import { DashboardPage } from '../features/dashboard/DashboardPage'
import { TemplateEditorPage } from '../features/templates/TemplateEditorPage'
import { TemplateListPage } from '../features/templates/TemplateListPage'
import { SendEmailPage } from '../features/send-email/SendEmailPage'
import { EmailHistoryPage } from '../features/history/EmailHistoryPage'
import { DlqPage } from '../features/dlq/DlqPage'
import { MailAssistantPage } from '../features/assistant/MailAssistantPage'
import { AccountPage } from '../features/account/AccountPage'

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<GuestRoute />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route element={<AppShellLayout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/profile" element={<AccountPage mode="profile" />} />
          <Route path="/account-details" element={<AccountPage mode="account" />} />
          <Route path="/templates" element={<TemplateListPage />} />
          <Route path="/templates/:id" element={<TemplateEditorPage viewOnly />} />
          <Route element={<ProtectedRoute roles={['ADMIN']} />}>
            <Route path="/templates/new" element={<TemplateEditorPage />} />
            <Route path="/templates/:id/edit" element={<TemplateEditorPage />} />
          </Route>
          <Route path="/send-email" element={<SendEmailPage />} />
          <Route path="/history" element={<EmailHistoryPage />} />
          <Route path="/assistant" element={<MailAssistantPage />} />
          <Route element={<ProtectedRoute roles={['ADMIN']} />}>
            <Route path="/dlq" element={<DlqPage />} />
          </Route>
        </Route>
      </Route>

      <Route path="/" element={<Navigate to="/dashboard" replace />} />
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  )
}
