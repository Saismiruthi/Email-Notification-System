
import { test, expect } from '@playwright/test'

function createToken() {
    const header = Buffer.from(
        JSON.stringify({ alg: 'RS256', typ: 'JWT' }),
    ).toString('base64url')

    const payload = Buffer.from(
        JSON.stringify({
            sub: 'user@example.com',
            role: 'USER',
            exp: Math.floor(Date.now() / 1000) + 3600,
        }),
    ).toString('base64url')

    return `${header}.${payload}.test-signature`
}

const emails = [
    {
        id: 101,
        recipient: 'alice@example.com',
        subject: 'Welcome Alice',
        status: 'SENT',
        attemptCount: 1,
        retryCount: 0,
        createdAt: '2027-01-01T10:00:00',
        sentAt: '2027-01-01T10:01:00',
    },
    {
        id: 102,
        recipient: 'bob@example.com',
        subject: 'Welcome Bob',
        status: 'FAILED',
        attemptCount: 3,
        retryCount: 2,
        createdAt: '2027-01-02T10:00:00',
        sentAt: null,
    },
]

test('filters email history by recipient, status and date', async ({ page }) => {
    const requestedUrls: string[] = []

    await page.addInitScript((token) => {
        sessionStorage.setItem('growfin.accessToken', token)
    }, createToken())

    await page.route('**/api/emails/cursor**', async (route) => {
        const request = route.request()
        const url = new URL(request.url())

        if (request.method() !== 'GET') {
            await route.continue()
            return
        }

        requestedUrls.push(request.url())

        const recipient = url.searchParams.get('recipient') ?? ''
        const status = url.searchParams.get('status') ?? ''
        const fromDate = url.searchParams.get('fromDate')
        const toDate = url.searchParams.get('toDate')

        const filteredEmails = emails.filter((email) => {
            const matchesRecipient = email.recipient
                .toLowerCase()
                .includes(recipient.toLowerCase())

            const matchesStatus = !status || email.status === status

            const createdAt = new Date(email.createdAt).getTime()

            const matchesFrom =
                !fromDate ||
                createdAt >= new Date(fromDate).getTime()

            const matchesTo =
                !toDate ||
                createdAt <
                new Date(toDate).getTime() + 24 * 60 * 60 * 1000

            return (
                matchesRecipient &&
                matchesStatus &&
                matchesFrom &&
                matchesTo
            )
        })

        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                content: filteredEmails,
                nextCursor: null,
                hasNext: false,
            }),
        })
    })

    await page.goto('/history')

    await expect(
        page.getByRole('heading', { name: 'Email History' }),
    ).toBeVisible()

    // Initially both records should be visible.
    await expect(page.getByText('alice@example.com')).toBeVisible()
    await expect(page.getByText('bob@example.com')).toBeVisible()

    // Filter by recipient.
    await page.getByLabel('Recipient').fill('alice@example.com')

    await expect(page.getByText('bob@example.com')).toHaveCount(0)
    await expect(page.getByText('alice@example.com')).toBeVisible()

    // Clear recipient before testing status.
    await page.getByLabel('Recipient').fill('')

    // Filter by status.
    const statusInput = page.getByRole('combobox', { name: 'Status' })

    await statusInput.click()
    await page.getByRole('option', { name: 'FAILED' }).click()

    await expect(page.getByText('bob@example.com')).toBeVisible()
    await expect(page.getByText('alice@example.com')).toHaveCount(0)

    // Clear selected status.
    await statusInput
        .locator('..')
        .locator('button.mantine-InputClearButton-root')
        .click()

    // Apply date range for January 1 only.
    await page.getByLabel('From').fill('2027-01-01')
    await page.getByLabel('To').fill('2027-01-01')

    await expect(page.getByText('alice@example.com')).toBeVisible()
    await expect(page.getByText('bob@example.com')).toHaveCount(0)

    // Clear filters and verify both records return.
    await page.getByRole('button', { name: 'Clear' }).click()

    await expect(page.getByText('alice@example.com')).toBeVisible()
    await expect(page.getByText('bob@example.com')).toBeVisible()

    expect(requestedUrls.length).toBeGreaterThan(1)
})
