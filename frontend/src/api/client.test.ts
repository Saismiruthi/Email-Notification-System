import { AxiosError, AxiosHeaders } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient, getStoredToken, storeToken } from './client'

describe('API client authentication handling', () => {
  beforeEach(() => {
    sessionStorage.clear()
    apiClient.defaults.adapter = undefined
  })

  it('clears the stored token and emits unauthorized on 401', async () => {
    storeToken('expired-token')
    const unauthorized = vi.fn()
    window.addEventListener('auth:unauthorized', unauthorized)
    apiClient.defaults.adapter = async () =>
      Promise.reject(new AxiosError('Unauthorized', 'ERR_BAD_RESPONSE', undefined, undefined, {
        status: 401,
        statusText: 'Unauthorized',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: { status: 401, errorCode: 'UNAUTHENTICATED', message: 'Authentication is required' },
      }))

    await expect(apiClient.get('/protected')).rejects.toBeDefined()
    expect(getStoredToken()).toBeNull()
    expect(unauthorized).toHaveBeenCalledOnce()
    window.removeEventListener('auth:unauthorized', unauthorized)
  })

  it('emits forbidden on 403', async () => {
    const forbidden = vi.fn()
    window.addEventListener('auth:forbidden', forbidden)
    apiClient.defaults.adapter = async () =>
      Promise.reject(new AxiosError('Forbidden', 'ERR_BAD_RESPONSE', undefined, undefined, {
        status: 403,
        statusText: 'Forbidden',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: { status: 403, errorCode: 'FORBIDDEN', message: 'Forbidden' },
      }))

    await expect(apiClient.get('/admin')).rejects.toBeDefined()
    expect(forbidden).toHaveBeenCalledOnce()
    window.removeEventListener('auth:forbidden', forbidden)
  })
})
