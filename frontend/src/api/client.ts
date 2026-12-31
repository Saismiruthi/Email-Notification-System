import axios from 'axios'
import type { ApiErrorResponse } from '../types/errors'

const TOKEN_KEY = 'growfin.accessToken'

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8081',
  headers: { 'Content-Type': 'application/json' },
})

export function getStoredToken(): string | null {
  return sessionStorage.getItem(TOKEN_KEY)
}

export function storeToken(token: string): void {
  sessionStorage.setItem(TOKEN_KEY, token)
}

export function clearStoredToken(): void {
  sessionStorage.removeItem(TOKEN_KEY)
}

apiClient.interceptors.request.use((config) => {
  const token = getStoredToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      clearStoredToken()
      window.dispatchEvent(new Event('auth:unauthorized'))
    }
    if (status === 403) {
      window.dispatchEvent(new Event('auth:forbidden'))
    }

    const apiError = error.response?.data as ApiErrorResponse | undefined
    if (apiError) {
      error.apiError = apiError
    }
    return Promise.reject(error)
  },
)
