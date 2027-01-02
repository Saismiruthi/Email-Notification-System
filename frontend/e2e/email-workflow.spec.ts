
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

const template = {
    id: 1,
    name: 'Welcome Email',
    subject: 'Welcome {{name}}',
    htmlBody: '<h1>Hello {{name}}</h1>',
    createdAt: '2027-01-01T10:00:00Z',
    updatedAt: '2027-01-01T10:00:00Z',
}

test('sends an email and verifies it in history', async ({ page }) => {
    let submittedEmail: {
        recipient: string
        templateId: number
        variables: Record<string, unknown>
    } | null = null

    page.on('response', response => {
        if (response.status() === 401 || response.status() === 403) {
            console.log('Auth error:', response.status(), response.url())
        }
    })

    await page.addInitScript((token) => {
        sessionStorage.setItem('growfin.accessToken', token)
    }, createToken())

    // Mock template loading.
// Template loading
    await page.route('**/api/templates', async (route) => {        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify([template]),
        })
    })

    // Mock email submission.
// Email submission and history
    await page.route(/\/api\/emails(?:\/[^?]*)?(?:\?.*)?$/, async (route) => {        if (route.request().method() === 'POST') {
            submittedEmail = route.request().postDataJSON()

            await route.fulfill({
                status: 202,
                contentType: 'application/json',
                body: JSON.stringify({
                    id: 101,
                    status: 'QUEUED',
                }),
            })
            return
        }

        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                content: submittedEmail
                    ? [{
                        id: 101,
                        recipient: submittedEmail.recipient,
                        subject: 'Welcome Sais',
                        status: 'QUEUED',
                        attemptCount: 0,
                        retryCount: 0,
                        createdAt: '2027-01-01T10:00:00Z',
                        sentAt: null,
                    }]
                    : [],
                page: {
                    size: 20,
                    number: 0,
                    totalElements: submittedEmail ? 1 : 0,
                    totalPages: submittedEmail ? 1 : 0,
                },
            }),
        })
    })

    // Mock template preview.
// Template preview
    await page.route('**/api/templates/1/preview', async (route) => {
        await route.fulfill({
            status: 200,
            contentType: 'application/json',
            body: JSON.stringify({
                subject: 'Welcome Sais',
                htmlBody: '<h1>Hello Sais</h1>',
            }),
        })
    })

    await page.goto('/send-email')

    await expect(
        page.getByRole('heading', { name: 'Send Email' }),
    ).toBeVisible()

    // Select template.
    await page.getByRole('combobox', { name: 'Template' }).click()
    await page.getByRole('option', { name: 'Welcome Email' }).click()

    // Enter recipient and template variable.
    await page.getByLabel('Recipient email').fill('sais@example.com')
    await page.getByLabel('Variable: name').fill('Sais')

    // Preview email.
    await page.getByRole('button', { name: 'Preview email' }).click()

    await expect(page.getByText('Welcome Sais')).toBeVisible()

    // Open send confirmation.
    await page.getByRole('button', { name: 'Send email' }).click()

    await expect(
        page.getByText(/Send this email to sais@example\.com/),
    ).toBeVisible()

    await page.getByRole('button', { name: 'Confirm and send' }).click()


    // Verify successful submission.
    await expect(
        page.getByText('Email #101 was accepted with status QUEUED.', {
            exact: true,
        })
    ).toBeVisible()
    expect(submittedEmail).toEqual({
        recipient: 'sais@example.com',
        templateId: 1,
        variables: {
            name: 'Sais',
        },
    })

    // Navigate to history.
    await page.getByRole('button', { name: 'View history' }).click()

    await expect(
        page.getByRole('heading', { name: 'Email History' }),
    ).toBeVisible()

    await expect(page.getByText('sais@example.com')).toBeVisible()
    await expect(page.getByText('Welcome Sais')).toBeVisible()
    await expect(
        page.getByRole('row', { name: 'View email' }).getByText('QUEUED')
    ).toBeVisible()})
