import { MantineProvider } from '@mantine/core'
import { Notifications } from '@mantine/notifications'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { LoginPage } from './LoginPage'
import { RegisterPage } from './RegisterPage'

vi.mock('../api/auth.api', () => ({
  login: vi.fn(),
  register: vi.fn(),
}))

function createToken(): string {
  const payload = btoa(JSON.stringify({
    sub: 'operator@example.com',
    role: 'USER',
    exp: Math.floor(Date.now() / 1000) + 3600,
  }))
  return `header.${payload}.signature`
}

function renderPage(page: 'login' | 'register') {
  return render(
    <MantineProvider>
      <Notifications />
      <MemoryRouter initialEntries={[`/${page}`]}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/dashboard" element={<div>Dashboard page</div>} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </MantineProvider>,
  )
}

describe('authentication pages', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.clearAllMocks()
  })

  it('submits login credentials and enters the protected application', async () => {
    const { login } = await import('../api/auth.api')
    vi.mocked(login).mockResolvedValue({ accessToken: createToken(), tokenType: 'Bearer' })
    const user = userEvent.setup()
    renderPage('login')

    await user.type(screen.getByLabelText(/email address/i), 'operator@example.com')
    await user.type(screen.getByLabelText(/^password/i), 'password123')
    await user.click(screen.getByRole('button', { name: /sign in/i }))

    expect(await screen.findByText('Dashboard page')).toBeInTheDocument()
  })

  it('submits registration and navigates to login', async () => {
    const { register } = await import('../api/auth.api')
    vi.mocked(register).mockResolvedValue()
    const user = userEvent.setup()
    renderPage('register')

    await user.type(screen.getByLabelText(/email address/i), 'operator@example.com')
    await user.type(screen.getByLabelText(/^password/i), 'password123')
    await user.click(screen.getByRole('button', { name: /create account/i }))

    await waitFor(() => expect(register).toHaveBeenCalledWith({
      email: 'operator@example.com',
      password: 'password123',
    }))
  })
})
