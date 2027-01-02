
import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import {
    cleanup,
    render,
    screen,
    waitFor,
    within
} from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { EmailHistoryPage } from './EmailHistoryPage'

const emailApi = vi.hoisted(() => ({
    getEmailHistoryCursor: vi.fn(),
    getEmailDetail: vi.fn(),
    cancelEmail: vi.fn(),
    retryEmail: vi.fn(),
}))

vi.mock('../../api/emails.api', () => emailApi)

const firstPage = {
    content: [
        {
            id: 101,
            recipient: 'alice@example.com',
            subject: 'Order confirmation',
            status: 'QUEUED',
            attemptCount: 0,
            retryCount: 0,
            createdAt: '2027-01-01T10:00:00Z',
            sentAt: null,
        },
    ],
    nextCursor: 'next-page-cursor',
    hasNext: true,
}

const secondPage = {
    content: [
        {
            id: 102,
            recipient: 'bob@example.com',
            subject: 'Payment confirmation',
            status: 'SENT',
            attemptCount: 1,
            retryCount: 0,
            createdAt: '2027-01-01T09:00:00Z',
            sentAt: '2027-01-01T09:01:00Z',
        },
    ],
    nextCursor: null,
    hasNext: false,
}

const queuedEmailDetail = {
    id: 101,
    recipient: 'alice@example.com',
    subject: 'Order confirmation',
    templateId: 1,
    renderedBody: '<p>Your order is confirmed.</p>',
    status: 'QUEUED',
    attemptCount: 0,
    retryCount: 0,
    lastError: null,
    createdAt: '2027-01-01T10:00:00Z',
    updatedAt: '2027-01-01T10:00:00Z',
    sentAt: null,
}

const failedEmailDetail = {
    ...queuedEmailDetail,
    status: 'FAILED',
    lastError: 'SMTP connection failed',
}

function renderHistory(initialEntry = '/history') {
    const queryClient = new QueryClient({
        defaultOptions: {
            queries: {
                retry: false,
                gcTime: 0,
            },
            mutations: {
                retry: false,
            },
        },
    })

    return render(
        <MantineProvider>
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialEntry]}>
                    <Routes>
                        <Route path="/history" element={<EmailHistoryPage />} />
                    </Routes>
                </MemoryRouter>
            </QueryClientProvider>
        </MantineProvider>,
    )
}

describe('EmailHistoryPage', () => {
    beforeEach(() => {
        vi.clearAllMocks()

        emailApi.getEmailHistoryCursor.mockResolvedValue(firstPage)
        emailApi.getEmailDetail.mockResolvedValue(queuedEmailDetail)
        emailApi.cancelEmail.mockResolvedValue({})
        emailApi.retryEmail.mockResolvedValue({})
    })

    afterEach(() => {
        cleanup()
    })

    it('renders email history records', async () => {
        renderHistory()

        expect(await screen.findByText('Order confirmation')).toBeTruthy()
        expect(screen.getByText('alice@example.com')).toBeTruthy()
        expect(screen.getByText('#101')).toBeTruthy()

        expect(emailApi.getEmailHistoryCursor).toHaveBeenCalled()
    })

    it('shows the empty state when no records exist', async () => {
        emailApi.getEmailHistoryCursor.mockResolvedValueOnce({
            content: [],
            nextCursor: null,
            hasNext: false,
        })

        renderHistory()

        expect(
            await screen.findByText(
                'No email records match the selected filters.',
            ),
        ).toBeTruthy()
    })

    it('shows an error and retries loading history', async () => {
        emailApi.getEmailHistoryCursor
            .mockRejectedValueOnce(new Error('Network error'))
            .mockResolvedValueOnce(firstPage)

        renderHistory()

        expect(
            await screen.findByText('Unable to load email history'),
        ).toBeTruthy()

        await userEvent.click(screen.getByRole('button', { name: 'Retry' }))

        expect(await screen.findByText('Order confirmation')).toBeTruthy()

        expect(emailApi.getEmailHistoryCursor).toHaveBeenCalledTimes(2)
    })

    it('filters email history by recipient', async () => {
        renderHistory()

        await screen.findByText('Order confirmation')

        const recipientInput = screen.getByLabelText('Recipient')

        await userEvent.type(recipientInput, 'alice@example.com')

        await waitFor(() => {
            expect(
                emailApi.getEmailHistoryCursor,
            ).toHaveBeenLastCalledWith(
                expect.objectContaining({
                    recipient: 'alice@example.com',
                    size: 20,
                }),
            )
        })
    })

    it('moves to the next and previous cursor pages', async () => {
        emailApi.getEmailHistoryCursor
            .mockResolvedValueOnce(firstPage)
            .mockResolvedValueOnce(secondPage)

        renderHistory()

        expect(await screen.findByText('Order confirmation')).toBeTruthy()

        await userEvent.click(screen.getByRole('button', { name: 'Next' }))

        expect(
            await screen.findByText('Payment confirmation'),
        ).toBeTruthy()

        expect(screen.getByText('Page 2')).toBeTruthy()

        await userEvent.click(screen.getByRole('button', { name: 'Previous' }))

        expect(await screen.findByText('Order confirmation')).toBeTruthy()
        expect(screen.getByText('Page 1')).toBeTruthy()
    })

    it('opens email details and allows cancellation of a queued email', async () => {
        emailApi.getEmailDetail.mockResolvedValueOnce(queuedEmailDetail)

        renderHistory()

        await screen.findByText('Order confirmation')

        await userEvent.click(
            screen.getByRole('row', { name: 'View email 101' }),
        )

        expect(
            await screen.findByTitle('Rendered email body')
        ).toBeTruthy()

        expect(
            screen.getAllByText('alice@example.com').length,
        ).toBeGreaterThan(0)

        await userEvent.click(
            await screen.findByRole('button', { name: 'Cancel' }),
        )

        await waitFor(() => {
            expect(emailApi.cancelEmail).toHaveBeenCalledWith(101)
        })
    })

    it('allows retrying a failed email', async () => {
        emailApi.getEmailDetail.mockResolvedValueOnce(failedEmailDetail)

        renderHistory()

        await screen.findByText('Order confirmation')

        await userEvent.click(
            screen.getByRole('row', { name: 'View email 101' }),
        )

        expect(
            await screen.findByText('SMTP connection failed'),
        ).toBeTruthy()

        await userEvent.click(
            await screen.findByRole('button', { name: 'Retry' }),
        )

        await waitFor(() => {
            expect(emailApi.retryEmail).toHaveBeenCalledWith(101)
        })
    })

    it('opens email details using the emailId URL parameter', async () => {
        renderHistory('/history?emailId=101')

        expect(
            await screen.findByTitle('Rendered email body'),
        ).toBeTruthy()

        expect(emailApi.getEmailDetail).toHaveBeenCalledWith(101)
    })

    it('clears selected email details when the drawer is closed', async () => {
        renderHistory()

        await screen.findByText('Order confirmation')

        await userEvent.click(
            screen.getByRole('row', { name: 'View email 101' }),
        )

        const drawer = await screen.findByRole('dialog', {
            name: 'Email details',
        })

        expect(
            within(drawer).getByTitle('Rendered email body'),
        ).toBeTruthy()

        await userEvent.click(
            within(drawer).getByRole('button', {
                name: 'Close email details',
            }),
        )

        await waitFor(() => {
            expect(
                screen.queryByTitle('Rendered email body'),
            ).toBeNull()
        })
    })
})
