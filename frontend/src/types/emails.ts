export type EmailStatus = 'QUEUED' | 'PROCESSING' | 'SENT' | 'FAILED' | 'CANCELLED'

export interface SendEmailRequest {
  recipient: string
  templateId: number
  variables: Record<string, unknown>
}

export interface SendEmailResponse {
  id: number
  status: EmailStatus
}

export interface EmailHistoryItem {
  id: number
  recipient: string
  subject: string
  status: EmailStatus
  attemptCount: number
  retryCount: number
  createdAt: string
  sentAt: string | null
}

export interface EmailDetail {
  id: number
  recipient: string
  subject: string
  templateId: number
  renderedBody: string
  status: EmailStatus
  attemptCount: number
  retryCount: number
  lastError: string | null
  createdAt: string
  updatedAt: string
  sentAt: string | null
}

export interface EmailHistoryPage {
  content: EmailHistoryItem[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}

export interface EmailHistoryFilters {
  status?: EmailStatus
  recipient?: string
  fromDate?: string
  toDate?: string
  page: number
  size: number
}
