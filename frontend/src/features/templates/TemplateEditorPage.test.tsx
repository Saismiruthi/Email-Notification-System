import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { TemplateEditorPage } from './TemplateEditorPage'

const templatesApi = vi.hoisted(() => ({
  getTemplate: vi.fn(),
  createTemplate: vi.fn(),
  updateTemplate: vi.fn(),
  previewTemplate: vi.fn(),
}))

const auth = vi.hoisted(() => ({
  user: { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 },
}))

vi.mock('../../api/templates.api', () => templatesApi)
vi.mock('../../auth/useAuth', () => ({ useAuth: () => auth }))

function renderEditor(path = '/templates/new') {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={[path]}>
          <Routes>
            <Route path="/templates/new" element={<TemplateEditorPage />} />
            <Route path="/templates/:id/edit" element={<TemplateEditorPage />} />
            <Route path="/templates" element={<div>Template list</div>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  )
}

describe('TemplateEditorPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    auth.user = { email: 'admin@example.com', role: 'ADMIN', expiresAt: Date.now() + 3600000 }
  })

  it('validates required fields', async () => {
    const user = userEvent.setup()
    renderEditor()
    await user.click(screen.getByRole('button', { name: 'Create template' }))
    expect(await screen.findByText('Template name is required')).toBeInTheDocument()
    expect(screen.getByText('Email subject is required')).toBeInTheDocument()
    expect(screen.getByText('HTML email body is required')).toBeInTheDocument()
  })

  it('creates a template and detects placeholders', async () => {
    templatesApi.createTemplate.mockResolvedValue({
      id: 1,
      name: 'Order',
      subject: 'Order {{orderId}}',
      htmlBody: '<p>Hello {{customerName}}</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    })
    const user = userEvent.setup()
    renderEditor()
    await user.type(screen.getByLabelText(/template name/i), 'Order')
    await user.type(screen.getByLabelText(/email subject/i), 'Order ')
    await user.paste('{{orderId}}')
    await user.type(screen.getByLabelText(/html email body/i), '<p>Hello ')
    await user.paste('{{customerName}}</p>')
    expect(screen.getByText('{{orderId}}')).toBeInTheDocument()
    expect(screen.getByText('{{customerName}}')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Create template' }))
    expect(await screen.findByText('Template list')).toBeInTheDocument()
  })

  it('loads an existing template for editing', async () => {
    templatesApi.getTemplate.mockResolvedValue({
      id: 7,
      name: 'Welcome',
      subject: 'Welcome {{name}}',
      htmlBody: '<p>Hello {{name}}</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    })
    renderEditor('/templates/7/edit')
    expect(await screen.findByDisplayValue('Welcome')).toBeInTheDocument()
    expect(screen.getByDisplayValue('Welcome {{name}}')).toBeInTheDocument()
  })

  it('calls preview API and displays backend-rendered result', async () => {
    templatesApi.getTemplate.mockResolvedValue({
      id: 7,
      name: 'Welcome',
      subject: 'Welcome {{name}}',
      htmlBody: '<p>Hello {{name}}</p>',
      createdAt: '2026-12-31T00:00:00',
      updatedAt: '2026-12-31T00:00:00',
    })
    templatesApi.previewTemplate.mockResolvedValue({
      subject: 'Welcome Ada',
      htmlBody: '<p>Hello Ada</p>',
    })
    const user = userEvent.setup()
    renderEditor('/templates/7/edit')
    await user.click(await screen.findByRole('button', { name: 'Preview email' }))
    expect(await screen.findByText('Welcome Ada')).toBeInTheDocument()
  })
})
