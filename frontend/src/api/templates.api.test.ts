
import { beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
}))

vi.mock('./client', () => ({ apiClient: api }))

import {
    createTemplate,
    deleteTemplate,
    getTemplate,
    getTemplates,
    previewTemplate,
    updateTemplate,
} from './templates.api'

describe('templates API', () => {
    beforeEach(() => vi.clearAllMocks())

    it('gets all templates', async () => {
        const data = [{ id: 1, name: 'Welcome' }]
        api.get.mockResolvedValue({ data })

        await expect(getTemplates()).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/templates')
    })

    it('gets a template by ID', async () => {
        const data = { id: 1, name: 'Welcome' }
        api.get.mockResolvedValue({ data })

        await expect(getTemplate(1)).resolves.toEqual(data)

        expect(api.get).toHaveBeenCalledWith('/api/templates/1')
    })

    it('creates a template', async () => {
        const request = {
            name: 'Welcome',
            subject: 'Hello {{name}}',
            htmlBody: '<p>Hello {{name}}</p>',
        }
        const data = { id: 1, ...request }
        api.post.mockResolvedValue({ data })

        await expect(createTemplate(request)).resolves.toEqual(data)

        expect(api.post).toHaveBeenCalledWith('/api/templates', request)
    })

    it('updates a template', async () => {
        const request = {
            name: 'Updated',
            subject: 'Hello {{name}}',
            htmlBody: '<p>Updated</p>',
        }
        const data = { id: 1, ...request }
        api.put.mockResolvedValue({ data })

        await expect(updateTemplate(1, request)).resolves.toEqual(data)

        expect(api.put).toHaveBeenCalledWith('/api/templates/1', request)
    })

    it('deletes a template', async () => {
        api.delete.mockResolvedValue({ data: undefined })

        await expect(deleteTemplate(1)).resolves.toBeUndefined()

        expect(api.delete).toHaveBeenCalledWith('/api/templates/1')
    })

    it('previews a template', async () => {
        const request = { variables: { name: 'Saais' } }
        const data = {
            subject: 'Hello Saais',
            htmlBody: '<p>Hello Saais</p>',
        }
        api.post.mockResolvedValue({ data })

        await expect(previewTemplate(1, request)).resolves.toEqual(data)

        expect(api.post).toHaveBeenCalledWith(
            '/api/templates/1/preview',
            request,
        )
    })
})
