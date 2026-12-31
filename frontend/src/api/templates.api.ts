import { apiClient } from './client'
import type {
  Template,
  TemplatePreview,
  TemplatePreviewRequest,
  TemplateRequest,
} from '../types/templates'

export async function getTemplates(): Promise<Template[]> {
  const response = await apiClient.get<Template[]>('/api/templates')
  return response.data
}

export async function getTemplate(id: number): Promise<Template> {
  const response = await apiClient.get<Template>(`/api/templates/${id}`)
  return response.data
}

export async function createTemplate(request: TemplateRequest): Promise<Template> {
  const response = await apiClient.post<Template>('/api/templates', request)
  return response.data
}

export async function updateTemplate(id: number, request: TemplateRequest): Promise<Template> {
  const response = await apiClient.put<Template>(`/api/templates/${id}`, request)
  return response.data
}

export async function deleteTemplate(id: number): Promise<void> {
  await apiClient.delete(`/api/templates/${id}`)
}

export async function previewTemplate(
  id: number,
  request: TemplatePreviewRequest,
): Promise<TemplatePreview> {
  const response = await apiClient.post<TemplatePreview>(
    `/api/templates/${id}/preview`,
    request,
  )
  return response.data
}
