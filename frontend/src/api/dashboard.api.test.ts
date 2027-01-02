
import { beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
    get: vi.fn(),
}))

vi.mock('./client', () => ({ apiClient: api }))

import { getEmailDetail, getRecentEmails } from './dashboard.api'

describe('dashboard API', () => {
    beforeEach(() => vi.clearAllMocks())

    it('gets recent emails with default pagination', async () => {
        const data = { content: [], totalElements: 0 }
        api.get.mockResolvedValue({ data })

        await expect(getRecentEmails()).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/emails', {
            params: { page: 0, size: 20 },
        })
    })

    it('gets recent emails with custom pagination', async () => {
        api.get.mockResolvedValue({ data: { content: [] } })

        await getRecentEmails(2, 50)

        expect(api.get).toHaveBeenCalledWith('/api/emails', {
            params: { page: 2, size: 50 },
        })
    })

    it('gets email details by ID', async () => {
        const data = { id: 42, recipient: 'user@example.com' }
        api.get.mockResolvedValue({ data })

        await expect(getEmailDetail(42)).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/emails/42')
    })
})
