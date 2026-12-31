export type EmailStatus = 'QUEUED' | 'PROCESSING' | 'SENT' | 'FAILED' | 'CANCELLED'

export interface AnalyticsSummary {
  totalEmails: number
  queued: number
  processing: number
  sent: number
  failed: number
  cancelled: number
  successRate: number
}

export interface DailyEmailActivity {
  date: string
  queued: number
  processing: number
  sent: number
  failed: number
  cancelled: number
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

export interface EmailDetail extends EmailHistoryItem {
  templateId: number
  renderedBody: string
  lastError: string | null
  updatedAt: string
  retryCount: number
}

export interface PagedEmailHistory {
  content: EmailHistoryItem[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}
