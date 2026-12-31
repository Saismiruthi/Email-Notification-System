import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { AuthProvider } from './AuthContext'
import { useAuth } from './useAuth'

function createToken(): string {
  const payload = btoa(JSON.stringify({
    sub: 'operator@example.com',
    role: 'USER',
    exp: Math.floor(Date.now() / 1000) + 3600,
  }))
  return `header.${payload}.signature`
}

function Consumer() {
  const { user, logout } = useAuth()
  return (
    <div>
      <span>{user?.email ?? 'signed out'}</span>
      <button onClick={logout}>Logout</button>
    </div>
  )
}

describe('AuthProvider logout', () => {
  beforeEach(() => sessionStorage.clear())

  it('clears authentication state', async () => {
    sessionStorage.setItem('growfin.accessToken', createToken())
    const user = userEvent.setup()
    render(<AuthProvider><Consumer /></AuthProvider>)

    expect(screen.getByText('operator@example.com')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Logout' }))
    expect(screen.getByText('signed out')).toBeInTheDocument()
  })
})
