import { apiClient } from './client'
import type { AnalyticsSummary, DailyEmailActivity } from '../types/dashboard'

function formatDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function getDateRange(days: number): { fromDate: string; toDate: string } {
  const to = new Date()
  const from = new Date(to)
  from.setDate(to.getDate() - (days - 1))
  return { fromDate: formatDate(from), toDate: formatDate(to) }
}

export async function getAnalyticsSummary(fromDate?: string, toDate?: string): Promise<AnalyticsSummary> {
  const response = await apiClient.get<AnalyticsSummary>('/api/analytics/summary', {
    params: { fromDate, toDate },
  })
  return response.data
}

export async function getDailyActivity(fromDate?: string, toDate?: string): Promise<DailyEmailActivity[]> {
  const response = await apiClient.get<DailyEmailActivity[]>('/api/analytics/daily', {
    params: { fromDate, toDate },
  })
  return response.data
}
