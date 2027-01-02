
import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { MailAssistantPage } from './MailAssistantPage'
import { detectAssistantIntent } from './assistant-intent'

const analyticsApi = vi.hoisted(() => ({
    getAnalyticsSummary: vi.fn(),
    getDailyActivity: vi.fn(),
    getDateRange: vi.fn(() => ({
        fromDate: '2026-12-25',
        toDate: '2026-12-31',
    })),
}))

const emailsApi = vi.hoisted(() => ({
    getEmailHistory: vi.fn(),
    sendEmail: vi.fn(),
}))

const templatesApi = vi.hoisted(() => ({
    getTemplates: vi.fn(),
    previewTemplate: vi.fn(),
}))

vi.mock('../../api/analytics.api', () => analyticsApi)
vi.mock('../../api/emails.api', () => emailsApi)
vi.mock('../../api/templates.api', () => templatesApi)

function renderAssistant() {
    return render(
        <MantineProvider>
            <Notifications />
            <MailAssistantPage />
        </MantineProvider>,
    )
}

describe('MailAssistantPage analytics intent', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    // Email and amount extraction coverage
    it.each([
        {
            prompt:
                'Compose an order confirmation email to saais@example.com. For customer Saais, order ID ORD-1, amount is Rs. 250.50.',
            expectedAmount: '₹250.50',
        },
        {
            prompt:
                'Compose an order confirmation email to saais@example.com for customer Saais, order ID ORD-2, amount: INR 2,499.',
            expectedAmount: '₹2,499',
        },
        {
            prompt:
                'Compose an order confirmation email to saais@example.com for customer Saais, order ID ORD-3, ₹500.',
            expectedAmount: '₹500',
        },
    ])(
        'extracts email and amount correctly: $expectedAmount',
        async ({ prompt, expectedAmount }) => {
            templatesApi.getTemplates.mockResolvedValue([
                {
                    id: 7,
                    name: 'Order confirmation',
                    subject: 'Order {{orderId}}',
                    htmlBody:
                        '<p>Hi {{customerName}}, amount {{amount}}</p>',
                    createdAt: '2026-12-31T00:00:00',
                    updatedAt: '2026-12-31T00:00:00',
                },
            ])

            templatesApi.previewTemplate.mockResolvedValue({
                subject: 'Order ORD-1',
                htmlBody: '<p>Preview</p>',
            })

            const user = userEvent.setup()
            renderAssistant()

            await user.type(screen.getByLabelText('Message'), prompt)
            await user.click(screen.getByRole('button', { name: 'Send' }))

            expect(
                await screen.findByRole('heading', { name: 'Email draft' }),
            ).toBeInTheDocument()

            expect(templatesApi.previewTemplate).toHaveBeenCalledWith(
                7,
                expect.objectContaining({
                    variables: expect.objectContaining({
                        amount: expectedAmount,
                    }),
                }),
            )
        },
    )

    it('asks for recipient when composing without an email address', async () => {
        const user = userEvent.setup()
        renderAssistant()

        await user.type(
            screen.getByLabelText('Message'),
            'Compose an order confirmation email',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(
            await screen.findByText(
                'Which recipient email address should I use?',
            ),
        ).toBeInTheDocument()

        expect(templatesApi.getTemplates).not.toHaveBeenCalled()
    })

    it('asks for recipient when searching email history without an address', async () => {
        const user = userEvent.setup()
        renderAssistant()

        await user.type(
            screen.getByLabelText('Message'),
            'Find emails sent to a customer',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(
            await screen.findByText(
                'Which recipient email address should I search?',
            ),
        ).toBeInTheDocument()

        expect(emailsApi.getEmailHistory).not.toHaveBeenCalled()
    })

    it('handles composition when no templates are available', async () => {
        templatesApi.getTemplates.mockResolvedValue([])

        const user = userEvent.setup()
        renderAssistant()

        await user.type(
            screen.getByLabelText('Message'),
            'Compose an email to saais@example.com',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(
            await screen.findByText(/No email templates are available/),
        ).toBeInTheDocument()
    })

    // Intent classification
    it.each([
        'Give me a delivery analytics summary for the last 7 days.',
        'Show me the delivery analytics for the last 7 days. What are the total emails, sent emails, queued emails, failed emails, and success rate?',
    ])('detects analytics prompt: %s', (prompt) => {
        expect(detectAssistantIntent(prompt)).toBe('DELIVERY_ANALYTICS')
    })

    it('classifies failed-email history independently', () => {
        expect(
            detectAssistantIntent('Show me all failed emails.'),
        ).toBe('EMAIL_HISTORY_SEARCH')
    })

    // Analytics
    it('calls summary and daily analytics without email-history API', async () => {
        analyticsApi.getAnalyticsSummary.mockResolvedValue({
            totalEmails: 42,
            sent: 35,
            queued: 3,
            processing: 2,
            failed: 1,
            cancelled: 1,
            successRate: 83.33,
        })

        analyticsApi.getDailyActivity.mockResolvedValue([
            {
                date: '2026-12-31',
                queued: 3,
                processing: 2,
                sent: 35,
                failed: 1,
                cancelled: 1,
            },
        ])

        const user = userEvent.setup()
        renderAssistant()

        await user.type(
            screen.getByLabelText('Message'),
            'Give me a delivery analytics summary for the last 7 days.',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(await screen.findByText(/Total emails: 42/)).toBeInTheDocument()
        expect(screen.getByText(/Sent emails: 35/)).toBeInTheDocument()
        expect(screen.getByText(/Queued emails: 3/)).toBeInTheDocument()
        expect(screen.getByText(/Processing emails: 2/)).toBeInTheDocument()
        expect(screen.getByText(/Failed emails: 1/)).toBeInTheDocument()
        expect(screen.getByText(/Cancelled emails: 1/)).toBeInTheDocument()
        expect(screen.getByText(/Success rate: 83.33%/)).toBeInTheDocument()

        expect(analyticsApi.getAnalyticsSummary).toHaveBeenCalled()
        expect(analyticsApi.getDailyActivity).toHaveBeenCalled()
        expect(emailsApi.getEmailHistory).not.toHaveBeenCalled()
    })

    it(
        'routes failed-email history after analytics without reusing the previous response',
        async () => {
            analyticsApi.getAnalyticsSummary.mockResolvedValue({
                totalEmails: 42,
                sent: 35,
                queued: 3,
                processing: 2,
                failed: 1,
                cancelled: 1,
                successRate: 83.33,
            })

            analyticsApi.getDailyActivity.mockResolvedValue([])

            emailsApi.getEmailHistory.mockResolvedValue({
                content: [
                    {
                        id: 99,
                        recipient: 'failed@example.com',
                        subject: 'Failed delivery',
                        status: 'FAILED',
                        attemptCount: 1,
                        retryCount: 0,
                        createdAt: '2026-12-31T00:00:00',
                        sentAt: null,
                    },
                ],
                page: {
                    size: 10,
                    number: 0,
                    totalElements: 1,
                    totalPages: 1,
                },
            })

            const user = userEvent.setup()
            renderAssistant()

            await user.type(
                screen.getByLabelText('Message'),
                'Give me a delivery analytics summary for the last 7 days.',
            )
            await user.click(screen.getByRole('button', { name: 'Send' }))

            expect(await screen.findByText(/Total emails: 42/)).toBeInTheDocument()

            await user.type(
                screen.getByLabelText('Message'),
                'Show me all failed emails.',
            )
            await user.click(screen.getByRole('button', { name: 'Send' }))

            expect(
                await screen.findByText(/I found 1 failed email/),
            ).toBeInTheDocument()

            expect(emailsApi.getEmailHistory).toHaveBeenCalledWith({
                status: 'FAILED',
                page: 0,
                size: 10,
            })
        },
        15000,
    )

    it('routes analytics after history and calls analytics APIs again', async () => {
        emailsApi.getEmailHistory.mockResolvedValue({
            content: [],
            page: {
                size: 10,
                number: 0,
                totalElements: 0,
                totalPages: 0,
            },
        })

        analyticsApi.getAnalyticsSummary.mockResolvedValue({
            totalEmails: 10,
            sent: 8,
            queued: 1,
            processing: 0,
            failed: 1,
            cancelled: 0,
            successRate: 80,
        })

        analyticsApi.getDailyActivity.mockResolvedValue([])

        const user = userEvent.setup()
        renderAssistant()

        await user.type(
            screen.getByLabelText('Message'),
            'Show me all failed emails.',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(
            await screen.findByText(/There are no failed emails/),
        ).toBeInTheDocument()

        await user.type(
            screen.getByLabelText('Message'),
            'What is the delivery success rate for the last 7 days?',
        )
        await user.click(screen.getByRole('button', { name: 'Send' }))

        expect(
            await screen.findByText(/Success rate: 80%/),
        ).toBeInTheDocument()

        expect(analyticsApi.getAnalyticsSummary).toHaveBeenCalled()
    })

    // Email composition and confirmation
    it(
        'prepares, previews and sends a composed email only after confirmation',
        async () => {
            templatesApi.getTemplates.mockResolvedValue([
                {
                    id: 7,
                    name: 'Order confirmation',
                    subject: 'Order {{orderId}}',
                    htmlBody: '<p>Hi {{customerName}}, amount {{amount}}</p>',
                    createdAt: '2026-12-31T00:00:00',
                    updatedAt: '2026-12-31T00:00:00',
                },
            ])

            templatesApi.previewTemplate.mockResolvedValue({
                subject: 'Order ORD-2026-101',
                htmlBody: '<p>Hi Saais, amount ₹1,499</p>',
            })

            emailsApi.sendEmail.mockResolvedValue({
                id: 42,
                status: 'QUEUED',
            })

            const user = userEvent.setup()
            renderAssistant()

            await user.type(
                screen.getByLabelText('Message'),
                'Compose an order confirmation email to smiruthisai22@gmail.com for customer Saais, order ID ORD-2026-101, amount ₹1,499.',
            )

            await user.click(screen.getByRole('button', { name: 'Send' }))

            expect(
                await screen.findByRole(
                    'heading',
                    { name: 'Email draft' },
                    { timeout: 10000 },
                ),
            ).toBeInTheDocument()

            expect(
                await screen.findByText(/Draft prepared using template/),
            ).toBeInTheDocument()

            expect(screen.getByLabelText('amount')).toHaveValue('₹1,499')

            expect(emailsApi.sendEmail).not.toHaveBeenCalled()

            await user.click(
                screen.getByRole('button', { name: 'Confirm and send' }),
            )

            expect(
                await screen.findByText(/Email #42 was accepted/),
            ).toBeInTheDocument()

            expect(emailsApi.sendEmail).toHaveBeenCalledOnce()
        },
        15000,
    )

    it(
        'keeps the draft and reports an API error when sending fails',
        async () => {
            templatesApi.getTemplates.mockResolvedValue([
                {
                    id: 7,
                    name: 'Order confirmation',
                    subject: 'Order {{orderId}}',
                    htmlBody: '<p>Hello {{customerName}}</p>',
                    createdAt: '2026-12-31T00:00:00',
                    updatedAt: '2026-12-31T00:00:00',
                },
            ])

            templatesApi.previewTemplate.mockResolvedValue({
                subject: 'Order ORD-2026-101',
                htmlBody: '<p>Hello Saais</p>',
            })

            emailsApi.sendEmail.mockRejectedValue(
                new Error('API unavailable'),
            )

            const user = userEvent.setup()
            renderAssistant()

            await user.type(
                screen.getByLabelText('Message'),
                'Compose email to smiruthisai22@gmail.com for customer Saais, order ID ORD-2026-101.',
            )

            await user.click(screen.getByRole('button', { name: 'Send' }))

            await user.click(
                await screen.findByRole('button', { name: 'Confirm and send' }),
            )

            expect(
                await screen.findByText(/The email could not be sent/),
            ).toBeInTheDocument()

            expect(
                screen.getByRole('button', { name: 'Confirm and send' }),
            ).toBeInTheDocument()
        },
        15000,
    )

    // Speech functionality
    it('does not automatically read assistant messages', async () => {
        const speak = vi.spyOn(window.speechSynthesis, 'speak')

        renderAssistant()

        expect(speak).not.toHaveBeenCalled()
    })

    it('reads only a selected assistant message and can stop playback', async () => {
        const speak = vi.spyOn(window.speechSynthesis, 'speak')
        const cancel = vi.spyOn(window.speechSynthesis, 'cancel')

        const user = userEvent.setup()
        renderAssistant()

        await user.click(
            screen.getAllByRole('button', {
                name: 'Read this message aloud',
            })[0],
        )

        expect(speak).toHaveBeenCalledOnce()

        await user.click(screen.getByRole('button', { name: 'Stop' }))

        expect(cancel).toHaveBeenCalled()
    })
})
