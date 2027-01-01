
import { apiClient } from './client'

import type {
    EmailDetail,
    EmailHistoryFilters,
    EmailHistoryPage,
    EmailHistoryCursorFilters,
    EmailHistoryCursorResponse,
    SendEmailRequest,
    SendEmailResponse,
} from '../types/emails'

export async function sendEmail(
    request: SendEmailRequest,
): Promise<SendEmailResponse> {
    const response = await apiClient.post<SendEmailResponse>(
        '/api/emails',
        request,
    )

    return response.data
}

export async function sendTestEmail(
    request: SendEmailRequest,
): Promise<SendEmailResponse & { testEmail: boolean }> {
    const response = await apiClient.post('/api/emails/test', request)

    return response.data
}

// Existing numbered pagination API
export async function getEmailHistory(
    filters: EmailHistoryFilters,
): Promise<EmailHistoryPage> {
    const response = await apiClient.get<EmailHistoryPage>('/api/emails', {
        params: filters,
    })

    return response.data
}

// New cursor pagination API
export async function getEmailHistoryCursor(
    filters: EmailHistoryCursorFilters,
): Promise<EmailHistoryCursorResponse> {
    const response = await apiClient.get<EmailHistoryCursorResponse>(
        '/api/emails/cursor',
        {
            params: filters,
        },
    )

    return response.data
}

export async function getEmailDetail(
    id: number,
): Promise<EmailDetail> {
    const response = await apiClient.get<EmailDetail>(`/api/emails/${id}`)

    return response.data
}

export async function cancelEmail(
    id: number,
    reason?: string,
): Promise<unknown> {
    const response = await apiClient.post(`/api/emails/${id}/cancel`, null, {
        params: { reason },
    })

    return response.data
}

export async function retryEmail(
    id: number,
    reason?: string,
): Promise<unknown> {
    const response = await apiClient.post(`/api/emails/${id}/retry`, null, {
        params: { reason },
    })

    return response.data
}
