import { MantineProvider } from '@mantine/core'
import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { ProtectedRoute } from './ProtectedRoute'

function renderProtectedRoute() {
  return render(
    <MantineProvider>
      <MemoryRouter initialEntries={['/dashboard']}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<div>Login page</div>} />
            <Route element={<ProtectedRoute />}>
              <Route path="/dashboard" element={<div>Dashboard page</div>} />
            </Route>
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </MantineProvider>,
  )
}

describe('ProtectedRoute', () => {
  beforeEach(() => sessionStorage.clear())

  it('redirects unauthenticated users to login', async () => {
    renderProtectedRoute()
    expect(await screen.findByText('Login page')).toBeInTheDocument()
  })
})
