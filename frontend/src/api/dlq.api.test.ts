
import { beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
    get: vi.fn(),
    post: vi.fn(),
}))

vi.mock('./client', () => ({ apiClient: api }))

import {
    getDeadLetter,
    getDeadLetters,
    replayDeadLetter,
} from './dlq.api'

describe('DLQ API', () => {
    beforeEach(() => vi.clearAllMocks())

    it('gets all dead letters', async () => {
        const data = [{ id: 1, emailMessageId: 100002 }]
        api.get.mockResolvedValue({ data })

        await expect(getDeadLetters()).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/dlq')
    })

    it('gets a dead letter by ID', async () => {
        const data = { id: 2, emailMessageId: 100003 }
        api.get.mockResolvedValue({ data })

        await expect(getDeadLetter(2)).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/dlq/2')
    })

    it('requests dead letter replay', async () => {
        const data = { id: 2, replayCount: 1 }
        api.post.mockResolvedValue({ data })

        await expect(replayDeadLetter(2)).resolves.toEqual(data)

        expect(api.post).toHaveBeenCalledWith('/api/dlq/2/replay')
    })
})
