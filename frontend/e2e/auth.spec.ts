
import { test, expect } from '@playwright/test'

function createToken(role = 'USER') {
    const header = Buffer.from(
        JSON.stringify({ alg: 'RS256', typ: 'JWT' }),
    ).toString('base64url')

    const payload = Buffer.from(
        JSON.stringify({
            sub: 'user@example.com',
            role,
            exp: Math.floor(Date.now() / 1000) + 3600,
        }),
    ).toString('base64url')

    return `${header}.${payload}.test-signature`
}

test('redirects unauthenticated users to login', async ({ page }) => {
    await page.goto('/history')

    await expect(page).toHaveURL(/\/login$/)
    await expect(
        page.getByRole('heading', { name: 'Welcome back' }),
    ).toBeVisible()
})

test('logs in successfully and opens dashboard', async ({ page }) => {
    // Mock other API requests first.
    // Mock email API requests only.
    await page.route(/\/api\/emails(?:\?.*)?$/, async (route) => {
        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                content: [],
                totalElements: 0,
                totalPages: 0,
            }),
        })
    })

    // Register the specific login mock after the general mock.
    await page.route('**/api/auth/login', async (route) => {
        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                accessToken: createToken('USER'),
                tokenType: 'Bearer',
            }),
        })
    })
    page.on('pageerror', error => {
        console.log('PAGE ERROR:', error.message)
    })

    page.on('console', message => {
        if (message.type() === 'error') console.log('CONSOLE ERROR:', message.text())
    })

    page.on('requestfailed', request => {
        console.log('REQUEST FAILED:', request.url(), request.failure()?.errorText)
    })

    page.on('response', async (response) => {
        const request = response.request()

        if (
            request.resourceType() === 'script' &&
            response.headers()['content-type']?.includes('application/json')
        ) {
            console.log('JS MODULE RETURNED JSON:', response.url())
            console.log('STATUS:', response.status())
            console.log(
                'BODY:',
                (await response.text()).slice(0, 500)
            )
        }
    })
    await page.goto('/login')

    await expect(
        page.getByRole('heading', { name: 'Welcome back' }),
    ).toBeVisible()

    await page.getByRole('textbox', { name: 'Email address' })
        .fill('user@example.com')

    await page.getByRole('textbox', { name: 'Password' })
        .fill('Password123!')

    await page.getByRole('button', { name: 'Sign in' }).click()

    await expect(page).toHaveURL(/\/dashboard$/)
    await expect(
        page.getByRole('heading', { name: 'Email Overview' }),
    ).toBeVisible()
})

test('shows an error for invalid credentials', async ({ page }) => {
    await page.route('**/api/auth/login', async (route) => {
        await route.fulfill({
            status: 401,
            contentType: 'application/json',
            body: JSON.stringify({
                message: 'Invalid email or password',
            }),
        })
    })

    await page.goto('/login')

    await page.getByRole('textbox', { name: 'Email address' })
        .fill('wrong@example.com')

    await page.getByRole('textbox', { name: 'Password' })
        .fill('WrongPassword123!')

    await page.getByRole('button', { name: 'Sign in' }).click()

    await expect(
        page.getByText('Invalid email or password'),
    ).toBeVisible()

    await expect(page).toHaveURL(/\/login$/)
})
