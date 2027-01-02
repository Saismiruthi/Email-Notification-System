
import { beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
    post: vi.fn(),
}))

vi.mock('./client', () => ({ apiClient: api }))

import { login, register } from './auth.api'

describe('authentication API', () => {
    beforeEach(() => vi.clearAllMocks())

    it('logs in and returns authentication response', async () => {
        const request = {
            email: 'user@example.com',
            password: 'Password123!',
        }

        const response = {
            accessToken: 'test-token',
            tokenType: 'Bearer',
        }

        api.post.mockResolvedValue({ data: response })

        await expect(login(request)).resolves.toEqual(response)

        expect(api.post).toHaveBeenCalledWith('/api/auth/login', request)
    })

    it('registers a user', async () => {
        const request = {
            email: 'newuser@example.com',
            password: 'Password123!',
        }

        api.post.mockResolvedValue({ data: undefined })

        await expect(register(request)).resolves.toBeUndefined()

        expect(api.post).toHaveBeenCalledWith('/api/auth/register', request)
    })
})
