
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from './client'
import {
    sendEmail,
    sendTestEmail,
    getEmailHistory,
    getEmailHistoryCursor,
    getEmailDetail,
    cancelEmail,
    retryEmail,
} from './emails.api'

vi.mock('./client', () => ({
    apiClient: {
        get: vi.fn(),
        post: vi.fn(),
    },
}))

describe('emails.api', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('sends an email and returns response data', async () => {
        const request = {
            recipient: 'test@example.com',
        } as unknown as Parameters<typeof sendEmail>[0]

        const expected = { id: 1 }

        vi.mocked(apiClient.post).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await sendEmail(request)

        expect(apiClient.post).toHaveBeenCalledWith(
            '/api/emails',
            request,
        )
        expect(result).toEqual(expected)
    })

    it('sends a test email and returns response data', async () => {
        const request = {
            recipient: 'test@example.com',
        } as unknown as Parameters<typeof sendTestEmail>[0]

        const expected = { id: 2, testEmail: true }

        vi.mocked(apiClient.post).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await sendTestEmail(request)

        expect(apiClient.post).toHaveBeenCalledWith(
            '/api/emails/test',
            request,
        )
        expect(result).toEqual(expected)
    })

    it('gets numbered email history using the supplied filters', async () => {
        const filters = {
            page: 0,
            size: 10,
        } as unknown as Parameters<typeof getEmailHistory>[0]

        const expected = { content: [], totalElements: 0 }

        vi.mocked(apiClient.get).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await getEmailHistory(filters)

        expect(apiClient.get).toHaveBeenCalledWith(
            '/api/emails',
            { params: filters },
        )
        expect(result).toEqual(expected)
    })

    it('gets cursor-based email history using the supplied filters', async () => {
        const filters = {
            size: 20,
        } as unknown as Parameters<typeof getEmailHistoryCursor>[0]

        const expected = {
            content: [],
            nextCursor: null,
            hasNext: false,
        }

        vi.mocked(apiClient.get).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await getEmailHistoryCursor(filters)

        expect(apiClient.get).toHaveBeenCalledWith(
            '/api/emails/cursor',
            { params: filters },
        )
        expect(result).toEqual(expected)
    })

    it('gets email details using the email ID', async () => {
        const id = 42
        const expected = { id, subject: 'Test email' }

        vi.mocked(apiClient.get).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await getEmailDetail(id)

        expect(apiClient.get).toHaveBeenCalledWith(
            `/api/emails/${id}`,
        )
        expect(result).toEqual(expected)
    })

    it('cancels an email with the supplied reason', async () => {
        const id = 42
        const reason = 'Duplicate email'
        const expected = { success: true }

        vi.mocked(apiClient.post).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await cancelEmail(id, reason)

        expect(apiClient.post).toHaveBeenCalledWith(
            `/api/emails/${id}/cancel`,
            null,
            { params: { reason } },
        )
        expect(result).toEqual(expected)
    })

    it('retries an email with the supplied reason', async () => {
        const id = 42
        const reason = 'Retry requested'
        const expected = { success: true }

        vi.mocked(apiClient.post).mockResolvedValueOnce({
            data: expected,
        } as never)

        const result = await retryEmail(id, reason)

        expect(apiClient.post).toHaveBeenCalledWith(
            `/api/emails/${id}/retry`,
            null,
            { params: { reason } },
        )
        expect(result).toEqual(expected)
    })
})
