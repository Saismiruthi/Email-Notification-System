
import { MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { AppShellLayout } from './AppShellLayout'

const auth = vi.hoisted(() => ({
    user: {
        email: 'admin@example.com',
        role: 'ADMIN',
        expiresAt: Date.now() + 3600000,
    },
    logout: vi.fn(),
}))

vi.mock('../auth/useAuth', () => ({
    useAuth: () => auth,
}))

describe('AppShellLayout profile menu', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    function renderLayout() {
        const queryClient = new QueryClient()
        vi.spyOn(queryClient, 'clear')

        render(
            <MantineProvider>
                <QueryClientProvider client={queryClient}>
                    <MemoryRouter initialEntries={['/dashboard']}>
                        <Routes>
                            <Route element={<AppShellLayout />}>
                                <Route
                                    path="/dashboard"
                                    element={<div>Dashboard</div>}
                                />
                                <Route
                                    path="/templates"
                                    element={<div>Templates page</div>}
                                />
                                <Route
                                    path="/profile"
                                    element={<div>Profile page</div>}
                                />
                                <Route
                                    path="/account-details"
                                    element={<div>Account details page</div>}
                                />
                            </Route>

                            <Route
                                path="/login"
                                element={<div>Login page</div>}
                            />
                        </Routes>
                    </MemoryRouter>
                </QueryClientProvider>
            </MantineProvider>,
        )

        return queryClient
    }

    it('opens and displays authenticated account information', async () => {
        const user = userEvent.setup()
        renderLayout()

        await user.click(
            screen.getByRole('button', {
                name: 'Open profile menu',
            }),
        )

        expect(
            await screen.findAllByText('admin@example.com'),
        ).toHaveLength(2)

        expect(
            screen.getAllByText('ADMIN').length,
        ).toBeGreaterThan(0)

        const menu = document.querySelector(
            '[data-menu-dropdown="true"]',
        )

        expect(menu).not.toBeNull()
        expect(menu).toHaveTextContent('Profile')
        expect(menu).toHaveTextContent('Account Details')
    })

    it('navigates to a workspace page when a navigation item is clicked', async () => {
        const user = userEvent.setup()
        renderLayout()

        await user.click(screen.getByText('Templates'))

        expect(
            await screen.findByText('Templates page'),
        ).toBeInTheDocument()
    })

    it('navigates to the Profile page from the profile menu', async () => {
        const user = userEvent.setup()
        renderLayout()

        await user.click(
            screen.getByRole('button', {
                name: 'Open profile menu',
            }),
        )

        await user.click(await screen.findByText('Profile'))

        expect(
            await screen.findByText('Profile page'),
        ).toBeInTheDocument()
    })

    it('navigates to Account Details from the profile menu', async () => {
        const user = userEvent.setup()
        renderLayout()

        await user.click(
            screen.getByRole('button', {
                name: 'Open profile menu',
            }),
        )

        await user.click(
            await screen.findByText('Account Details'),
        )

        expect(
            await screen.findByText('Account details page'),
        ).toBeInTheDocument()
    })

    it('signs out, clears the query cache, and redirects to login', async () => {
        const user = userEvent.setup()
        const queryClient = renderLayout()

        await user.click(
            screen.getByRole('button', {
                name: 'Open profile menu',
            }),
        )

        await user.click(await screen.findByText('Sign Out'))

        expect(auth.logout).toHaveBeenCalledOnce()
        expect(queryClient.clear).toHaveBeenCalledOnce()

        expect(
            await screen.findByText('Login page'),
        ).toBeInTheDocument()
    })
})
