import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { SendEmailPage } from './SendEmailPage'

const templatesApi = vi.hoisted(() => ({
  getTemplates: vi.fn(),
  previewTemplate: vi.fn(),
}))

const emailsApi = vi.hoisted(() => ({
  sendEmail: vi.fn(),
}))

vi.mock('../../api/templates.api', () => templatesApi)
vi.mock('../../api/emails.api', () => emailsApi)

const template = {
  id: 7,
  name: 'Order confirmation',
  subject: 'Order {{orderId}}',
  htmlBody: '<p>Hello {{customerName}}</p>',
  createdAt: '2026-12-31T00:00:00',
  updatedAt: '2026-12-31T00:00:00',
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <SendEmailPage />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  )
}

describe('SendEmailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('renders safely with an empty template list', async () => {
    templatesApi.getTemplates.mockResolvedValue([])
    renderPage()
    expect(await screen.findByText('No templates are available. Create a template before sending email.')).toBeInTheDocument()
  })

  it('selects a template and initializes variable inputs', async () => {
    templatesApi.getTemplates.mockResolvedValue([template])
    const user = userEvent.setup()
    renderPage()

    const templateSelect = await screen.findByRole('combobox', { name: 'Template' })
    await user.click(templateSelect)
    await user.click(await screen.findByText('Order confirmation'))
    expect(await screen.findByLabelText(/Variable: orderId/)).toHaveValue('')
    expect(screen.getByLabelText(/Variable: customerName/)).toHaveValue('')
  })

  it('previews and sends only after confirmation', async () => {
    templatesApi.getTemplates.mockResolvedValue([template])
    templatesApi.previewTemplate.mockResolvedValue({
      subject: 'Order 123',
      htmlBody: '<p>Hello Ada</p>',
    })
    emailsApi.sendEmail.mockResolvedValue({ id: 42, status: 'QUEUED' })
    const user = userEvent.setup()
    renderPage()

    const templateSelect = await screen.findByRole('combobox', { name: 'Template' })
    await user.click(templateSelect)
    await user.click(await screen.findByText('Order confirmation'))
    await user.type(screen.getByLabelText(/Recipient email/), 'ada@example.com')
    await user.type(screen.getByLabelText(/Variable: orderId/), '123')
    await user.type(screen.getByLabelText(/Variable: customerName/), 'Ada')
    await user.click(screen.getByRole('button', { name: 'Preview email' }))

    expect(await screen.findByText('Order 123')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Send email' }))
    expect(await screen.findByText('Confirm email send')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Confirm and send' }))
    expect(await screen.findAllByText(/Email #42 was accepted/)).not.toHaveLength(0)
  })
})
