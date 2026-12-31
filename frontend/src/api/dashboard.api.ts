import { apiClient } from './client'
import type { EmailDetail, PagedEmailHistory } from '../types/dashboard'

export async function getRecentEmails(page = 0, size = 20): Promise<PagedEmailHistory> {
  const response = await apiClient.get<PagedEmailHistory>('/api/emails', {
    params: { page, size },
  })
  return response.data
}

export async function getEmailDetail(id: number): Promise<EmailDetail> {
  const response = await apiClient.get<EmailDetail>(`/api/emails/${id}`)
  return response.data
}
