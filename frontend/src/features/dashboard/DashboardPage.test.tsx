import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { DashboardPage } from './DashboardPage'

const analyticsApi = vi.hoisted(() => ({
  getAnalyticsSummary: vi.fn(),
  getDailyActivity: vi.fn(),
  getDateRange: vi.fn(() => ({
    fromDate: '2026-12-25',
    toDate: '2026-12-31',
  })),
}))

const dashboardApi = vi.hoisted(() => ({
  getRecentEmails: vi.fn(),
  getEmailDetail: vi.fn(),
}))

const auth = vi.hoisted(() => ({
  user: { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 },
}))

vi.mock('../../api/analytics.api', () => analyticsApi)
vi.mock('../../api/dashboard.api', () => dashboardApi)
vi.mock('../../auth/useAuth', () => ({ useAuth: () => auth }))

const summary = {
  totalEmails: 42,
  queued: 3,
  processing: 2,
  sent: 35,
  failed: 1,
  cancelled: 1,
  successRate: 83.33,
}

const history = {
  content: [{
    id: 101,
    recipient: 'customer@example.com',
    subject: 'Order confirmed',
    status: 'SENT',
    attemptCount: 1,
    retryCount: 0,
    createdAt: '2026-12-31T09:00:00',
    sentAt: '2026-12-31T09:01:00',
  }],
  page: { size: 20, number: 0, totalElements: 1, totalPages: 1 },
}

function renderDashboard() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return render(
    <MantineProvider>
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <DashboardPage />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  )
}

describe('DashboardPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    auth.user = { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 }
    analyticsApi.getAnalyticsSummary.mockResolvedValue(summary)
    analyticsApi.getDailyActivity.mockResolvedValue([{
      date: '2026-12-31',
      queued: 3,
      processing: 2,
      sent: 35,
      failed: 1,
      cancelled: 1,
    }])
    dashboardApi.getRecentEmails.mockResolvedValue(history)
  })

  it('renders analytics, chart, and recent email activity', async () => {
    renderDashboard()

    expect(await screen.findByText('Email Overview')).toBeInTheDocument()
    expect(await screen.findByText('42')).toBeInTheDocument()
    expect(screen.getByText('83.33%')).toBeInTheDocument()
    expect(screen.getByText('Email activity')).toBeInTheDocument()
    expect(screen.getByText('customer@example.com')).toBeInTheDocument()
  })

  it('shows loading skeletons initially', () => {
    analyticsApi.getAnalyticsSummary.mockImplementation(() => new Promise(() => {}))
    analyticsApi.getDailyActivity.mockImplementation(() => new Promise(() => {}))
    dashboardApi.getRecentEmails.mockImplementation(() => new Promise(() => {}))
    renderDashboard()
    expect(document.querySelector('.mantine-Skeleton-root')).toBeInTheDocument()
  })

  it('shows an empty chart state and empty recent activity', async () => {
    analyticsApi.getDailyActivity.mockResolvedValue([])
    dashboardApi.getRecentEmails.mockResolvedValue({
      content: [],
      page: { size: 20, number: 0, totalElements: 0, totalPages: 0 },
    })
    renderDashboard()

    expect(await screen.findByText('No email activity was recorded in this period.')).toBeInTheDocument()
    expect(await screen.findByText('No email records are available.')).toBeInTheDocument()
  })

  it('shows API failure and retry controls', async () => {
    analyticsApi.getAnalyticsSummary.mockRejectedValue(new Error('Analytics unavailable'))
    renderDashboard()
    expect(await screen.findByText('Unable to load analytics')).toBeInTheDocument()
    expect(screen.getAllByRole('button', { name: 'Retry' }).length).toBeGreaterThan(0)
  })

  it('does not call analytics for non-admin users', async () => {
    auth.user = { email: 'user@example.com', role: 'USER', expiresAt: Date.now() + 3600000 }
    renderDashboard()

    expect(await screen.findByText('Analytics access restricted')).toBeInTheDocument()
    expect(analyticsApi.getAnalyticsSummary).not.toHaveBeenCalled()
    expect(analyticsApi.getDailyActivity).not.toHaveBeenCalled()
  })

  it('opens email details from the recent table', async () => {
    dashboardApi.getEmailDetail.mockResolvedValue({
      ...history.content[0],
      templateId: 1,
      renderedBody: '<p>Confirmed</p>',
      lastError: null,
      updatedAt: '2026-12-31T09:01:00',
    })
    const user = userEvent.setup()
    renderDashboard()

    await user.click(await screen.findByLabelText('View email 101'))
    expect(await screen.findByTitle('Rendered email body')).toBeInTheDocument()
  })
})
