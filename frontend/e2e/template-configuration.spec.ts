
import { test, expect } from '@playwright/test'
import {Template} from "../src/types/templates";

function createToken() {
    const header = Buffer.from(
        JSON.stringify({ alg: 'RS256', typ: 'JWT' }),
    ).toString('base64url')

    const payload = Buffer.from(
        JSON.stringify({
            sub: 'admin@example.com',
            role: 'ADMIN',
            exp: Math.floor(Date.now() / 1000) + 3600,
        }),
    ).toString('base64url')

    return `${header}.${payload}.test-signature`
}

test('creates, edits and previews an email template', async ({ page }) => {
    const templates = [
        {
            id: 1,
            name: 'Order',
            subject: 'Welcome {{name}}',
            htmlBody: '<p>Hello {{name}}</p>',
            createdAt: '2027-01-01T10:00:00Z',
            updatedAt: '2027-01-01T10:00:00Z',
        },
    ]

    let createdRequest: {
        name: string
        subject: string
        htmlBody: string
    } | null = null

    let updatedRequest: {
        name: string
        subject: string
        htmlBody: string
    } | null = null

    let previewRequest: {
        variables: Record<string, unknown>
    } | null = null

    await page.addInitScript((token) => {
        sessionStorage.setItem('growfin.accessToken', token)
    }, createToken())

    await page.route('**://localhost:8082/api/templates**', async (route) => {
        const request = route.request()
        const url = new URL(request.url())
        const method = request.method()

        // Get all templates.
        if (method === 'GET' && url.pathname === '/api/templates') {
            await route.fulfill({
                status: 200,
                contentType: 'application/json',
                body: JSON.stringify(templates),
            })
            return
        }

        // Create a template.
        if (method === 'POST' && url.pathname === '/api/templates') {
            const requestBody = request.postDataJSON() as {
                name: string
                subject: string
                htmlBody: string
            }

            createdRequest = requestBody

            const newTemplate: Template = {
                id: 1,
                ...requestBody,
                createdAt: '2027-01-01T10:00:00Z',
                updatedAt: '2027-01-01T10:00:00Z',
            }

            templates[0] = newTemplate

            await route.fulfill({
                status: 201,
                contentType: 'application/json',
                body: JSON.stringify(newTemplate),
            })
            return
        }

        // Get one template for editing.
        if (method === 'GET' && url.pathname === '/api/templates/1') {
            await route.fulfill({
                status: 200,
                contentType: 'application/json',
                body: JSON.stringify(templates[0]),
            })
            return
        }

        // Update an existing template.
        if (method === 'PUT' && url.pathname === '/api/templates/1') {
            const requestBody = request.postDataJSON() as {
                name: string
                subject: string
                htmlBody: string
            }

            updatedRequest = requestBody

            const updatedTemplate: Template = {
                ...templates[0],
                ...requestBody,
                updatedAt: '2027-01-01T11:00:00Z',
            }

            templates[0] = updatedTemplate
            templates[0] = updatedTemplate

            await route.fulfill({
                status: 200,
                contentType: 'application/json',
                body: JSON.stringify(updatedTemplate),
            })
            return
        }

        // Preview the template.
        if (
            method === 'POST' &&
            url.pathname === '/api/templates/1/preview'
        ) {
            previewRequest = request.postDataJSON()

            await route.fulfill({
                status: 200,
                contentType: 'application/json',
                body: JSON.stringify({
                    subject: 'Welcome back Ada',
                    htmlBody: '<p>Hello Ada</p>',
                }),
            })
            return
        }

        await route.continue()
    })

    // Open the template creation page.
    await page.goto('/templates/new')

    await expect(
        page.getByRole('heading', { name: 'Create Template' }),
    ).toBeVisible()

    // Fill template details.
    await page.getByLabel('Template name').fill('Order')
    await page.getByLabel('Email subject').fill('Welcome {{name}}')
    await page.getByLabel('HTML email body').fill('<p>Hello {{name}}</p>')

    // Verify placeholder detection.
    await expect(
        page.getByText('{{name}}', { exact: true }).last(),
    ).toBeVisible()
    // Create the template.
    await page.getByRole('button', { name: 'Create template' }).click()

    await expect(
        page.getByRole('heading', { name: 'Email Templates' }),
    ).toBeVisible()

    expect(createdRequest).toEqual({
        name: 'Order',
        subject: 'Welcome {{name}}',
        htmlBody: '<p>Hello {{name}}</p>',
    })

    // Open the template for editing.
    await page.getByRole('button', { name: 'Edit Order' }).click()

    await expect(
        page.getByRole('heading', { name: 'Edit Template' }),
    ).toBeVisible()

    // Update the subject.
    await page.getByLabel('Email subject').fill('Welcome back {{name}}')

    // Request backend-rendered preview.
    await page.getByRole('button', { name: 'Preview email' }).click()

    await expect(page.getByText('Welcome back Ada')).toBeVisible()

    expect(previewRequest).toEqual({
        variables: {
            name: 'Sample name',
        },
    })

    // Save the updated template.
    await page.getByRole('button', { name: 'Save changes' }).click()

    await expect(
        page.getByRole('heading', { name: 'Email Templates' }),
    ).toBeVisible()

    expect(updatedRequest).toEqual({
        name: 'Order',
        subject: 'Welcome back {{name}}',
        htmlBody: '<p>Hello {{name}}</p>',
    })

    await expect(page.getByText('Welcome back {{name}}')).toBeVisible()
})
