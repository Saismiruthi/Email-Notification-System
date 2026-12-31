import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { TemplateListPage } from './TemplateListPage'

const templatesApi = vi.hoisted(() => ({
  getTemplates: vi.fn(),
  deleteTemplate: vi.fn(),
}))

const auth = vi.hoisted(() => ({
  user: { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 },
}))

vi.mock('../../api/templates.api', () => templatesApi)
vi.mock('../../auth/useAuth', () => ({ useAuth: () => auth }))

function renderList() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <TemplateListPage />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  )
}

describe('TemplateListPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    auth.user = { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 }
  })

  it('renders templates and supports search', async () => {
    templatesApi.getTemplates.mockResolvedValue([{
      id: 1,
      name: 'Order confirmation',
      subject: 'Order {{orderId}}',
      htmlBody: '<p>Hello</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    }])
    const user = userEvent.setup()
    renderList()

    expect(await screen.findByText('Order confirmation')).toBeInTheDocument()
    await user.type(screen.getByPlaceholderText('Search by name or subject'), 'missing')
    expect(await screen.findByText('No templates found')).toBeInTheDocument()
  })

  it('shows empty state', async () => {
    templatesApi.getTemplates.mockResolvedValue([])
    renderList()
    expect(await screen.findByText('No templates found')).toBeInTheDocument()
  })

  it('shows API error and retry', async () => {
    templatesApi.getTemplates.mockRejectedValue(new Error('Unavailable'))
    renderList()
    expect(await screen.findByText('Unable to load templates')).toBeInTheDocument()
  })

  it('requires confirmation before deleting', async () => {
    templatesApi.getTemplates.mockResolvedValue([{
      id: 1,
      name: 'Unused',
      subject: 'Subject',
      htmlBody: '<p>Body</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    }])
    const user = userEvent.setup()
    renderList()
    await user.click(await screen.findByRole('button', { name: 'Delete Unused' }))
    expect(await screen.findByText('Delete template?')).toBeInTheDocument()
    expect(await screen.findByText(/This action cannot be undone/)).toBeInTheDocument()
  })

  it('hides admin actions from USER', async () => {
    auth.user = { email: 'user@example.com', role: 'USER', expiresAt: Date.now() + 3600000 }
    templatesApi.getTemplates.mockResolvedValue([{
      id: 1,
      name: 'Read only',
      subject: 'Subject',
      htmlBody: '<p>Body</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    }])
    renderList()
    expect(await screen.findByText('Read only')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Create Template' })).not.toBeInTheDocument()
  })
})
