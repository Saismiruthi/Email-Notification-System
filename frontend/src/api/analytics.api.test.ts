
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
    get: vi.fn(),
}))

vi.mock('./client', () => ({ apiClient: api }))

import {
    getAnalyticsSummary,
    getDailyActivity,
    getDateRange,
} from './analytics.api'

describe('analytics API', () => {
    beforeEach(() => vi.clearAllMocks())
    afterEach(() => vi.useRealTimers())

    it('calculates a date range', () => {
        vi.useFakeTimers()
        vi.setSystemTime(new Date(2027, 0, 2, 12))

        expect(getDateRange(7)).toEqual({
            fromDate: '2026-12-27',
            toDate: '2027-01-02',
        })
    })

    it('gets analytics summary', async () => {
        const data = { totalEmails: 10, sent: 8, failed: 2 }
        api.get.mockResolvedValue({ data })

        await expect(
            getAnalyticsSummary('2027-01-01', '2027-01-02'),
        ).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith(
            '/api/analytics/summary',
            { params: { fromDate: '2027-01-01', toDate: '2027-01-02' } },
        )
    })

    it('gets daily activity', async () => {
        const data = [{ date: '2027-01-02', sent: 5 }]
        api.get.mockResolvedValue({ data })

        await expect(
            getDailyActivity('2027-01-01', '2027-01-02'),
        ).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith(
            '/api/analytics/daily',
            { params: { fromDate: '2027-01-01', toDate: '2027-01-02' } },
        )
    })
})
